package com.localdrive.app.ui.screens

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.localdrive.app.R
import com.localdrive.app.ui.components.SvgIcon
import com.localdrive.app.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.zip.ZipFile

data class InstalledAppEntry(
    val label: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val apkPath: String,
    val isSystem: Boolean,
    val isSplit: Boolean,
    val sizeBytes: Long
)

data class ApkInfoModel(
    val label: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val permissions: List<String>,
    val dexCount: Int,
    val resCount: Int,
    val libCount: Int,
    val sigIssuer: String,
    val sigMd5: String,
    val sigSha1: String,
    val sigSha256: String
)

@Composable
fun ApkExtractorScreen(
    destDir: File,
    onOpenApkAsZip: (File) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var apps by remember { mutableStateOf<List<InstalledAppEntry>>(emptyList()) }
    var search by remember { mutableStateOf("") }
    var showSystem by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var extracting by remember { mutableStateOf(false) }
    var inspectFile by remember { mutableStateOf<File?>(null) }

    LaunchedEffect(showSystem) {
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val flags = PackageManager.GET_META_DATA
            val list = pm.getInstalledApplications(flags).mapNotNull { ai ->
                val isSys = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                if (!showSystem && isSys) return@mapNotNull null
                val pi = runCatching { pm.getPackageInfo(ai.packageName, 0) }.getOrNull() ?: return@mapNotNull null
                val vCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
                val apkFile = File(ai.sourceDir)
                val isSplit = !ai.splitSourceDirs.isNullOrEmpty()
                InstalledAppEntry(
                    label = pm.getApplicationLabel(ai).toString(),
                    packageName = ai.packageName,
                    versionName = pi.versionName ?: "1.0",
                    versionCode = vCode,
                    apkPath = ai.sourceDir,
                    isSystem = isSys,
                    isSplit = isSplit,
                    sizeBytes = apkFile.length()
                )
            }.sortedBy { it.label.lowercase() }
            apps = list
        }
    }

    val filtered = remember(apps, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) apps
        else apps.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
    }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Search installed apps") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(selected = !showSystem, onClick = { showSystem = false }, label = { Text("User Apps") })
            FilterChip(selected = showSystem, onClick = { showSystem = true }, label = { Text("Include System") })
            Spacer(Modifier.weight(1f))
            Button(
                enabled = selected.isNotEmpty() && !extracting,
                onClick = {
                    extracting = true
                    scope.launch(Dispatchers.IO) {
                        destDir.mkdirs()
                        var count = 0
                        apps.filter { it.packageName in selected }.forEach { entry ->
                            val cleanLabel = entry.label.replace(Regex("[\\/:*?\"<>| ]"), "_")
                            val out = File(destDir, "${cleanLabel}_v${entry.versionName}.apk")
                            runCatching { File(entry.apkPath).copyTo(out, overwrite = true); count++ }
                        }
                        selected = emptySet()
                        extracting = false
                        onMessage("Extracted $count APK(s) to ${destDir.name}")
                    }
                }
            ) {
                Text(if (extracting) "Extracting..." else "Extract (${selected.size})")
            }
        }
        Text("Destination: ${destDir.absolutePath}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(modifier = Modifier.weight(1f)) {
            items(filtered, key = { it.packageName }) { app ->
                val isChecked = app.packageName in selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { inspectFile = File(app.apkPath) }
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isChecked,
                        onCheckedChange = { c -> selected = if (c) selected + app.packageName else selected - app.packageName }
                    )
                    SvgIcon(R.drawable.ic_archive, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (app.isSplit) "${app.label} [SPLIT]" else app.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${app.packageName} · v${app.versionName} · ${FormatUtils.formatSize(app.sizeBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(onClick = {
                        scope.launch(Dispatchers.IO) {
                            destDir.mkdirs()
                            val cleanLabel = app.label.replace(Regex("[\\/:*?\"<>| ]"), "_")
                            val out = File(destDir, "${cleanLabel}_v${app.versionName}.apk")
                            runCatching { File(app.apkPath).copyTo(out, overwrite = true) }
                                .onSuccess { onMessage("Saved ${out.name}") }
                                .onFailure { onMessage("Extract failed: ${it.message}") }
                        }
                    }) { Text("Extract") }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            }
        }
    }

    inspectFile?.let { apkFile ->
        ApkInspectorDialog(
            apkFile = apkFile,
            onDismiss = { inspectFile = null },
            onOpenAsZip = { inspectFile = null; onOpenApkAsZip(apkFile) }
        )
    }
}

@Composable
fun ApkInspectorDialog(
    apkFile: File,
    onDismiss: () -> Unit,
    onOpenAsZip: () -> Unit
) {
    val context = LocalContext.current
    var info by remember { mutableStateOf<ApkInfoModel?>(null) }

    LaunchedEffect(apkFile.absolutePath) {
        withContext(Dispatchers.IO) {
            info = parseApkInfo(context.packageManager, apkFile)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("APK Inspector") },
        text = {
            val m = info
            if (m == null) {
                Text("Inspecting APK...")
            } else {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(m.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Package: ${m.packageName}", style = MaterialTheme.typography.bodySmall)
                    Text("Version: ${m.versionName} (${m.versionCode})", style = MaterialTheme.typography.bodySmall)
                    Text("SDK: min ${m.minSdk} / target ${m.targetSdk}", style = MaterialTheme.typography.bodySmall)
                    Text("Structure: ${m.dexCount} DEX · ${m.resCount} res · ${m.libCount} lib", style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("Signature / Certificate", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text("Issuer: ${m.sigIssuer}", style = MaterialTheme.typography.labelSmall)
                    Text("MD5: ${m.sigMd5}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall)
                    Text("SHA-1: ${m.sigSha1}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall)
                    Text("SHA-256: ${m.sigSha256}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall)
                    if (m.permissions.isNotEmpty()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text("Permissions (${m.permissions.size})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        m.permissions.take(15).forEach { p ->
                            Text("• ${p.substringAfterLast('.')}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onOpenAsZip) { Text("View as ZIP") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = {
                    runCatching {
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, "application/vnd.android.package-archive")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(intent)
                    }
                }) { Text("Install") }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}

private fun parseApkInfo(pm: PackageManager, apkFile: File): ApkInfoModel {
    val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        PackageManager.GET_PERMISSIONS or PackageManager.GET_SIGNING_CERTIFICATES
    } else {
        @Suppress("DEPRECATION")
        PackageManager.GET_PERMISSIONS or PackageManager.GET_SIGNATURES
    }
    val pi = pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
    val ai = pi?.applicationInfo?.apply {
        sourceDir = apkFile.absolutePath
        publicSourceDir = apkFile.absolutePath
    }
    val label = if (ai != null) runCatching { pm.getApplicationLabel(ai).toString() }.getOrDefault(apkFile.name) else apkFile.name
    val vCode = if (pi == null) 0L else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
    val sigBytes = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pi?.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
        } else {
            @Suppress("DEPRECATION")
            pi?.signatures?.firstOrNull()?.toByteArray()
        }
    }.getOrNull()

    var issuer = "Unavailable"
    var md5 = "-"
    var sha1 = "-"
    var sha256 = "-"
    if (sigBytes != null) {
        md5 = MessageDigest.getInstance("MD5").digest(sigBytes).joinToString("") { "%02X".format(it) }
        sha1 = MessageDigest.getInstance("SHA-1").digest(sigBytes).joinToString("") { "%02X".format(it) }
        sha256 = MessageDigest.getInstance("SHA-256").digest(sigBytes).joinToString("") { "%02X".format(it) }
        issuer = runCatching {
            val cf = CertificateFactory.getInstance("X.509")
            val cert = cf.generateCertificate(ByteArrayInputStream(sigBytes)) as X509Certificate
            cert.issuerDN.name
        }.getOrDefault("Unknown")
    }

    var dex = 0; var res = 0; var lib = 0
    runCatching {
        ZipFile(apkFile).use { zf ->
            val en = zf.entries()
            while (en.hasMoreElements()) {
                val n = en.nextElement().name
                when {
                    n.endsWith(".dex") -> dex++
                    n.startsWith("res/") -> res++
                    n.startsWith("lib/") -> lib++
                }
            }
        }
    }

    return ApkInfoModel(
        label = label,
        packageName = pi?.packageName ?: "unknown",
        versionName = pi?.versionName ?: "?",
        versionCode = vCode,
        minSdk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) ai?.minSdkVersion ?: 0 else 0,
        targetSdk = ai?.targetSdkVersion ?: 0,
        permissions = pi?.requestedPermissions?.toList().orEmpty(),
        dexCount = dex,
        resCount = res,
        libCount = lib,
        sigIssuer = issuer,
        sigMd5 = md5,
        sigSha1 = sha1,
        sigSha256 = sha256
    )
}
