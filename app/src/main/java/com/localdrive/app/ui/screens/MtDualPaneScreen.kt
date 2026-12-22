package com.localdrive.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.localdrive.app.R
import com.localdrive.app.data.fs.StorageManager
import com.localdrive.app.data.model.DriveItem
import com.localdrive.app.data.model.StorageSource
import com.localdrive.app.ui.components.SvgIcon
import com.localdrive.app.ui.components.iconForItem
import com.localdrive.app.ui.components.tintForItem
import com.localdrive.app.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun MtDualPaneScreen(
    storage: StorageManager,
    showHidden: Boolean,
    onOpenFile: (File) -> Unit,
    onMessage: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var topDir by remember { mutableStateOf(storage.vaultRoot) }
    var bottomDir by remember { mutableStateOf(storage.deviceRoot) }
    var activePane by remember { mutableIntStateOf(0) } // 0 = top, 1 = bottom
    var selectedTop by remember { mutableStateOf<String?>(null) }
    var selectedBottom by remember { mutableStateOf<String?>(null) }
    var topItems by remember { mutableStateOf<List<DriveItem>>(emptyList()) }
    var bottomItems by remember { mutableStateOf<List<DriveItem>>(emptyList()) }
    var refreshTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(topDir.absolutePath, bottomDir.absolutePath, refreshTick, showHidden) {
        withContext(Dispatchers.IO) {
            val s1 = if (topDir.absolutePath.startsWith(storage.vaultRoot.absolutePath)) StorageSource.VAULT else StorageSource.DEVICE
            val s2 = if (bottomDir.absolutePath.startsWith(storage.vaultRoot.absolutePath)) StorageSource.VAULT else StorageSource.DEVICE
            topItems = storage.listDirectory(topDir, s1, showHidden, emptySet(), emptyMap())
                .sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
            bottomItems = storage.listDirectory(bottomDir, s2, showHidden, emptySet(), emptyMap())
                .sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
        }
    }

    val activeSelectedPath = if (activePane == 0) selectedTop else selectedBottom
    val targetDir = if (activePane == 0) bottomDir else topDir

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Pane 1 (Top)
        DualPanePanel(
            title = if (topDir.canonicalPath == storage.vaultRoot.canonicalPath) "VAULT" else topDir.name,
            dir = topDir,
            items = topItems,
            isActive = activePane == 0,
            selectedPath = selectedTop,
            modifier = Modifier.weight(1f),
            onActivate = { activePane = 0 },
            onUp = { topDir.parentFile?.let { topDir = it; selectedTop = null } },
            onSwitchVault = { topDir = storage.vaultRoot; selectedTop = null },
            onSwitchDevice = { topDir = storage.deviceRoot; selectedTop = null },
            onItemClick = { item ->
                activePane = 0
                if (item.isDirectory) { topDir = item.toFile(); selectedTop = null }
                else onOpenFile(item.toFile())
            },
            onItemLongClick = { item ->
                activePane = 0
                selectedTop = if (selectedTop == item.path) null else item.path
            }
        )

        // MT Action Bridge Bar between panes
        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    enabled = activeSelectedPath != null,
                    onClick = {
                        val src = File(activeSelectedPath ?: return@Button)
                        scope.launch(Dispatchers.IO) {
                            storage.copyItem(src, targetDir)
                                .onSuccess { onMessage("Copied to ${targetDir.name}") }
                                .onFailure { onMessage(it.message ?: "Copy failed") }
                            refreshTick++
                        }
                    },
                    modifier = Modifier.weight(1f).height(36.dp),
                    shape = RoundedCornerShape(10.dp)
                ) { Text("Copy ->", style = MaterialTheme.typography.labelMedium) }

                OutlinedButton(
                    enabled = activeSelectedPath != null,
                    onClick = {
                        val src = File(activeSelectedPath ?: return@OutlinedButton)
                        scope.launch(Dispatchers.IO) {
                            storage.moveItem(src, targetDir)
                                .onSuccess {
                                    if (activePane == 0) selectedTop = null else selectedBottom = null
                                    onMessage("Moved to ${targetDir.name}")
                                }
                                .onFailure { onMessage(it.message ?: "Move failed") }
                            refreshTick++
                        }
                    },
                    modifier = Modifier.weight(1f).height(36.dp),
                    shape = RoundedCornerShape(10.dp)
                ) { Text("Move ->", style = MaterialTheme.typography.labelMedium) }

                OutlinedButton(
                    enabled = activeSelectedPath != null,
                    onClick = {
                        val src = File(activeSelectedPath ?: return@OutlinedButton)
                        scope.launch(Dispatchers.IO) {
                            storage.moveToTrash(src)
                                .onSuccess {
                                    if (activePane == 0) selectedTop = null else selectedBottom = null
                                    onMessage("Moved to Trash")
                                }
                                .onFailure { onMessage(it.message ?: "Delete failed") }
                            refreshTick++
                        }
                    },
                    modifier = Modifier.weight(0.8f).height(36.dp),
                    shape = RoundedCornerShape(10.dp)
                ) { Text("Del", style = MaterialTheme.typography.labelMedium) }
            }
        }

        // Pane 2 (Bottom)
        DualPanePanel(
            title = if (bottomDir.canonicalPath == storage.deviceRoot.canonicalPath) "DEVICE" else bottomDir.name,
            dir = bottomDir,
            items = bottomItems,
            isActive = activePane == 1,
            selectedPath = selectedBottom,
            modifier = Modifier.weight(1f),
            onActivate = { activePane = 1 },
            onUp = { bottomDir.parentFile?.let { bottomDir = it; selectedBottom = null } },
            onSwitchVault = { bottomDir = storage.vaultRoot; selectedBottom = null },
            onSwitchDevice = { bottomDir = storage.deviceRoot; selectedBottom = null },
            onItemClick = { item ->
                activePane = 1
                if (item.isDirectory) { bottomDir = item.toFile(); selectedBottom = null }
                else onOpenFile(item.toFile())
            },
            onItemLongClick = { item ->
                activePane = 1
                selectedBottom = if (selectedBottom == item.path) null else item.path
            }
        )
    }
}

@Composable
private fun DualPanePanel(
    title: String,
    dir: File,
    items: List<DriveItem>,
    isActive: Boolean,
    selectedPath: String?,
    modifier: Modifier,
    onActivate: () -> Unit,
    onUp: () -> Unit,
    onSwitchVault: () -> Unit,
    onSwitchDevice: () -> Unit,
    onItemClick: (DriveItem) -> Unit,
    onItemLongClick: (DriveItem) -> Unit
) {
    val borderColor = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Column(
        modifier = modifier
            .fillMaxWidth()
            .border(if (isActive) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable { onActivate() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onUp, modifier = Modifier.size(32.dp)) {
                SvgIcon(R.drawable.ic_back, modifier = Modifier.size(16.dp))
            }
            Text(
                text = "$title  ·  ${dir.absolutePath}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text("V", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable { onSwitchVault() }.padding(horizontal = 6.dp, vertical = 4.dp))
            Text("D", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable { onSwitchDevice() }.padding(horizontal = 6.dp, vertical = 4.dp))
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (items.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Empty folder", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(items, key = { it.path }) { item ->
                    val isSel = item.path == selectedPath
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isSel) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else androidx.compose.ui.graphics.Color.Transparent)
                            .clickable { onItemClick(item) }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SvgIcon(iconForItem(item), tint = tintForItem(item), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(item.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(
                            if (item.isDirectory) "${item.childCount}" else FormatUtils.formatSize(item.sizeBytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (isSel) "SEL" else "+",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { onItemLongClick(item) }.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                }
            }
        }
    }
}
