package com.localdrive.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.localdrive.app.R
import com.localdrive.app.data.model.DriveItem
import com.localdrive.app.data.model.DuplicateGroup
import com.localdrive.app.data.model.ServerState
import com.localdrive.app.ui.components.EmptyStateView
import com.localdrive.app.ui.components.FileListShimmer
import com.localdrive.app.ui.components.SvgIcon
import com.localdrive.app.ui.components.TextInputDialog
import com.localdrive.app.util.FormatUtils

@Composable
fun EncryptedVaultScreen(
    items: List<DriveItem>,
    onDecrypt: (DriveItem) -> Unit,
    onDelete: (DriveItem) -> Unit
) {
    if (items.isEmpty()) {
        EmptyStateView(
            illustrationRes = R.drawable.ic_illus_security_vault,
            title = "Encrypted Vault is empty",
            subtitle = "Long-press any file in Files and tap 'Move to Encrypted Vault (AES-256)' to lock it here."
        )
    } else {
        LazyColumn(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(items, key = { it.path }) { item ->
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SvgIcon(R.drawable.ic_lock, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                            Text("AES-256 · ${FormatUtils.formatSize(item.sizeBytes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = { onDecrypt(item) }) { Text("Unlock") }
                        Spacer(Modifier.width(6.dp))
                        OutlinedButton(onClick = { onDelete(item) }) { SvgIcon(R.drawable.ic_trash, modifier = Modifier.size(16.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
fun DuplicateFinderScreen(
    groups: List<DuplicateGroup>,
    isScanning: Boolean,
    scanFile: String,
    onScan: () -> Unit,
    onCleanGroup: (DuplicateGroup) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Duplicate Finder", style = MaterialTheme.typography.titleLarge)
                Text("2-pass scan: exact size + SHA-256 verification", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(enabled = !isScanning, onClick = onScan) {
                Text(if (isScanning) "Scanning..." else "Scan Now")
            }
        }
        Spacer(Modifier.height(12.dp))
        if (isScanning) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            Text("Checking: $scanFile", style = MaterialTheme.typography.bodySmall, maxLines = 1)
            Spacer(Modifier.height(12.dp))
            FileListShimmer()
        } else if (groups.isEmpty()) {
            EmptyStateView(
                illustrationRes = R.drawable.ic_illus_empty_folder,
                title = "No duplicates found",
                subtitle = "Tap Scan Now to detect identical files and reclaim storage.",
                ctaLabel = "Start Scan",
                onCtaClick = onScan
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(groups, key = { it.hash }) { group ->
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("${group.files.size} copies · ${FormatUtils.formatSize(group.reclaimableBytes)} reclaimable", fontWeight = FontWeight.SemiBold)
                                OutlinedButton(onClick = { onCleanGroup(group) }) { Text("Keep 1") }
                            }
                            Spacer(Modifier.height(6.dp))
                            group.files.forEach { f ->
                                Text("• ${f.name} (${FormatUtils.formatSize(f.sizeBytes)})", style = MaterialTheme.typography.bodySmall, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WifiTransferScreen(
    serverState: ServerState,
    onToggleServer: () -> Unit
) {
    val active = serverState.isRunning && serverState.isWifiMode
    val qrBitmap = remember(serverState.url, active) {
        if (active) FormatUtils.generateQrBitmap(serverState.url, 480) else null
    }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SvgIcon(R.drawable.ic_wifi, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(12.dp))
        Text("Local Wi-Fi / QR Transfer", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(6.dp))
        Text(
            "Share the current folder with any PC or phone on the same Wi-Fi/Hotspot without internet.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
        if (active && qrBitmap != null) {
            Surface(shape = RoundedCornerShape(16.dp), color = androidx.compose.ui.graphics.Color.White, shadowElevation = 2.dp) {
                Image(bitmap = qrBitmap.asImageBitmap(), contentDescription = "QR Code", modifier = Modifier.size(220.dp).padding(12.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text(serverState.url, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(16.dp))
        }
        Button(onClick = onToggleServer, shape = RoundedCornerShape(24.dp)) {
            Text(if (active) "Stop Wi-Fi Server" else "Start Wi-Fi Server")
        }
    }
}

@Composable
fun SettingsScreen(
    themeMode: String,
    dynamicColor: Boolean,
    showHidden: Boolean,
    hasPin: Boolean,
    biometricEnabled: Boolean,
    hasAllFilesAccess: Boolean,
    onThemeMode: (String) -> Unit,
    onDynamicColor: (Boolean) -> Unit,
    onShowHidden: (Boolean) -> Unit,
    onSetPin: (String) -> Unit,
    onDisableLock: () -> Unit,
    onBiometric: (Boolean) -> Unit
) {
    val context = LocalContext.current
    var showPinDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Appearance", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("SYSTEM" to "System", "LIGHT" to "Light", "DARK" to "Dark").forEach { (k, label) ->
                FilterChip(selected = themeMode == k, onClick = { onThemeMode(k) }, label = { Text(label) })
            }
        }
        SettingSwitchRow("Material You Dynamic Color", "Adapt colors from wallpaper (Android 12+)", dynamicColor, onDynamicColor)
        SettingSwitchRow("Show Hidden Files", "Display dotfiles starting with '.'", showHidden, onShowHidden)

        HorizontalDivider()
        Text("Security", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Text("PIN App Lock", style = MaterialTheme.typography.bodyLarge)
                Text(if (hasPin) "Enabled (4-digit SHA-256 hash)" else "Not set", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (hasPin) {
                OutlinedButton(onClick = onDisableLock) { Text("Disable") }
            } else {
                Button(onClick = { showPinDialog = true }) { Text("Set PIN") }
            }
        }
        SettingSwitchRow("Biometric Unlock", "Use fingerprint / face to unlock", biometricEnabled, onBiometric, enabled = hasPin)

        HorizontalDivider()
        Text("Device Storage Access", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Text("All Files Access", style = MaterialTheme.typography.bodyLarge)
                Text(if (hasAllFilesAccess) "Granted" else "Required for /sdcard browsing", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!hasAllFilesAccess && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Button(onClick = {
                    val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))
                    context.startActivity(intent)
                }) { Text("Grant") }
            }
        }
    }

    if (showPinDialog) {
        TextInputDialog(
            title = "Set 4-Digit PIN",
            label = "PIN (4 digits)",
            confirmLabel = "Save",
            onDismiss = { showPinDialog = false },
            onConfirm = { pin ->
                if (pin.length == 4 && pin.all { it.isDigit() }) {
                    onSetPin(pin)
                    showPinDialog = false
                }
            }
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}
