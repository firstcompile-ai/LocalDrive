package com.localdrive.app.ui.screens

import android.os.StatFs
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExitToApp
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.localdrive.app.data.fs.StorageManager
import com.localdrive.app.data.model.DriveItem
import com.localdrive.app.data.model.StorageSource
import com.localdrive.app.data.prefs.AppPrefs
import com.localdrive.app.ui.components.iconForItem
import com.localdrive.app.ui.components.tintForItem
import com.localdrive.app.ui.components.SvgIcon
import com.localdrive.app.ui.theme.MtAccentBlue
import com.localdrive.app.util.FormatUtils
import com.localdrive.app.util.HashUtils
import com.localdrive.app.util.PermissionsUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class MtFilter(val label: String) {
    ALL("All"), FOLDERS("Folders"), FILES("Files"), CODE("Code"),
    IMAGES("Images"), APKS("APKs"), ARCHIVES("Archives")
}

private enum class MtSort(val label: String) {
    NAME_ASC("Name (A–Z)"), NAME_DESC("Name (Z–A)"),
    DATE_DESC("Newest first"), DATE_ASC("Oldest first"),
    SIZE_DESC("Largest first"), SIZE_ASC("Smallest first")
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MtDualPaneScreen(
    storage: StorageManager,
    prefs: AppPrefs,
    showHidden: Boolean,
    externalJumpRequest: Pair<Int, String>? = null,
    onJumpHandled: () -> Unit = {},
    onToggleHidden: (Boolean) -> Unit,
    onOpenMenu: () -> Unit,
    onOpenTerminal: (File) -> Unit,
    onOpenPreferences: () -> Unit,
    onImportFiles: () -> Unit,
    onImportFolder: () -> Unit,
    onOpenFile: (File) -> Unit,
    onCreateZip: (List<File>, File, String) -> Unit,
    onMessage: (String) -> Unit,
    onExit: () -> Unit
) {
    val scope = rememberCoroutineScope()

    val defaultLeft = remember {
        val saved = prefs.leftPanePath ?: prefs.leftHomePath
        if (saved != null && File(saved).exists() && File(saved).isDirectory) File(saved) else storage.vaultRoot
    }
    val defaultRight = remember {
        val saved = prefs.rightPanePath ?: prefs.rightHomePath
        if (saved != null && File(saved).exists() && File(saved).isDirectory) File(saved) else storage.deviceRoot
    }

    var leftDir by remember { mutableStateOf(defaultLeft) }
    var rightDir by remember { mutableStateOf(defaultRight) }
    var activePane by remember { mutableIntStateOf(0) } // 0 = left, 1 = right

    val leftBackStack = remember { mutableStateListOf<String>() }
    val leftFwdStack = remember { mutableStateListOf<String>() }
    val rightBackStack = remember { mutableStateListOf<String>() }
    val rightFwdStack = remember { mutableStateListOf<String>() }

    var leftItems by remember { mutableStateOf<List<DriveItem>>(emptyList()) }
    var rightItems by remember { mutableStateOf<List<DriveItem>>(emptyList()) }
    var leftSelected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var rightSelected by remember { mutableStateOf<Set<String>>(emptySet()) }

    var refreshTick by remember { mutableIntStateOf(0) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(MtFilter.ALL) }
    var activeSort by remember { mutableStateOf(MtSort.NAME_ASC) }

    var showFilterDialog by remember { mutableStateOf(false) }
    var showSortDialog by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showGoToPathDialog by remember { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<DriveItem?>(null) }
    var renameTarget by remember { mutableStateOf<DriveItem?>(null) }
    var propsTarget by remember { mutableStateOf<DriveItem?>(null) }
    var permsTarget by remember { mutableStateOf<DriveItem?>(null) }
    var hashTarget by remember { mutableStateOf<File?>(null) }
    var deleteConfirmFiles by remember { mutableStateOf<List<File>?>(null) }
    var lastBackPressMs by remember { mutableStateOf(0L) }

    val activeDir = if (activePane == 0) leftDir else rightDir
    val otherDir = if (activePane == 0) rightDir else leftDir
    val activeSelected = if (activePane == 0) leftSelected else rightSelected

    fun navigatePane(pane: Int, dest: File, recordBack: Boolean = true) {
        if (!dest.exists() || !dest.isDirectory) {
            onMessage("Cannot open folder: ${dest.name}")
            return
        }
        if (pane == 0) {
            if (recordBack && leftDir.absolutePath != dest.absolutePath) {
                leftBackStack.add(leftDir.absolutePath)
                leftFwdStack.clear()
            }
            leftDir = dest
            leftSelected = emptySet()
            prefs.leftPanePath = dest.absolutePath
        } else {
            if (recordBack && rightDir.absolutePath != dest.absolutePath) {
                rightBackStack.add(rightDir.absolutePath)
                rightFwdStack.clear()
            }
            rightDir = dest
            rightSelected = emptySet()
            prefs.rightPanePath = dest.absolutePath
        }
    }

    LaunchedEffect(externalJumpRequest) {
        val req = externalJumpRequest ?: return@LaunchedEffect
        val targetPane = if (req.first in 0..1) req.first else activePane
        val dir = File(req.second)
        if (dir.exists() && dir.isDirectory) {
            activePane = targetPane
            navigatePane(targetPane, dir)
        }
        onJumpHandled()
    }

    fun applyFilterAndSort(raw: List<DriveItem>, applySearch: Boolean): List<DriveItem> {
        var list = raw
        if (applySearch && searchQuery.isNotBlank()) {
            val q = searchQuery.trim().lowercase(Locale.US)
            list = list.filter { it.name.lowercase(Locale.US).contains(q) }
        }
        list = when (activeFilter) {
            MtFilter.ALL -> list
            MtFilter.FOLDERS -> list.filter { it.isDirectory }
            MtFilter.FILES -> list.filter { !it.isDirectory }
            MtFilter.CODE -> list.filter {
                !it.isDirectory && it.name.substringAfterLast('.', "").lowercase(Locale.US) in
                    setOf("kt", "java", "js", "ts", "html", "css", "json", "xml", "py", "sh", "md", "txt", "gradle", "kts", "c", "cpp", "h", "csv", "yaml", "yml")
            }
            MtFilter.IMAGES -> list.filter {
                !it.isDirectory && it.name.substringAfterLast('.', "").lowercase(Locale.US) in
                    setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "svg")
            }
            MtFilter.APKS -> list.filter {
                !it.isDirectory && it.name.lowercase(Locale.US).endsWith(".apk")
            }
            MtFilter.ARCHIVES -> list.filter {
                !it.isDirectory && it.name.substringAfterLast('.', "").lowercase(Locale.US) in
                    setOf("zip", "tar", "gz", "tgz", "7z", "rar", "jar", "apk")
            }
        }
        return when (activeSort) {
            MtSort.NAME_ASC -> list.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase(Locale.US) }))
            MtSort.NAME_DESC -> list.sortedWith(compareBy<DriveItem>({ !it.isDirectory }).thenByDescending { it.name.lowercase(Locale.US) })
            MtSort.DATE_DESC -> list.sortedWith(compareBy<DriveItem>({ !it.isDirectory }).thenByDescending { it.lastModified })
            MtSort.DATE_ASC -> list.sortedWith(compareBy({ !it.isDirectory }, { it.lastModified }))
            MtSort.SIZE_DESC -> list.sortedWith(compareBy<DriveItem>({ !it.isDirectory }).thenByDescending { it.sizeBytes })
            MtSort.SIZE_ASC -> list.sortedWith(compareBy({ !it.isDirectory }, { it.sizeBytes }))
        }
    }

    LaunchedEffect(leftDir.absolutePath, rightDir.absolutePath, refreshTick, showHidden, activeFilter, activeSort, searchQuery, activePane) {
        withContext(Dispatchers.IO) {
            val s1 = if (leftDir.absolutePath.startsWith(storage.vaultRoot.absolutePath)) StorageSource.VAULT else StorageSource.DEVICE
            val s2 = if (rightDir.absolutePath.startsWith(storage.vaultRoot.absolutePath)) StorageSource.VAULT else StorageSource.DEVICE
            val rawLeft = storage.listDirectory(leftDir, s1, showHidden, emptySet(), emptyMap())
            val rawRight = storage.listDirectory(rightDir, s2, showHidden, emptySet(), emptyMap())
            leftItems = applyFilterAndSort(rawLeft, activePane == 0)
            rightItems = applyFilterAndSort(rawRight, activePane == 1)
        }
    }

    val activeItems = if (activePane == 0) leftItems else rightItems
    val folderCount = activeItems.count { it.isDirectory }
    val fileCount = activeItems.count { !it.isDirectory }
    val diskLabel = remember(activeDir.absolutePath, refreshTick) {
        runCatching {
            val stat = StatFs(activeDir.absolutePath)
            val total = stat.blockCountLong * stat.blockSizeLong
            val avail = stat.availableBlocksLong * stat.blockSizeLong
            val used = (total - avail).coerceAtLeast(0L)
            "${formatCompactGb(used)}/${formatCompactGb(total)}"
        }.getOrDefault("--")
    }

    // Classic MT OnBack stack
    BackHandler {
        when {
            actionTarget != null -> actionTarget = null
            renameTarget != null -> renameTarget = null
            propsTarget != null -> propsTarget = null
            permsTarget != null -> permsTarget = null
            hashTarget != null -> hashTarget = null
            showCreateDialog -> showCreateDialog = false
            showGoToPathDialog -> showGoToPathDialog = false
            showFilterDialog -> showFilterDialog = false
            showSortDialog -> showSortDialog = false
            showSearchBar -> { showSearchBar = false; searchQuery = "" }
            activeSelected.isNotEmpty() -> {
                if (activePane == 0) leftSelected = emptySet() else rightSelected = emptySet()
            }
            activeDir.parentFile != null && activeDir.parentFile!!.canRead() -> {
                navigatePane(activePane, activeDir.parentFile!!)
            }
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressMs < 1800L) {
                    onExit()
                } else {
                    lastBackPressMs = now
                    onMessage("Press back again to exit")
                }
            }
        }
    }

    val mtBarBg = Color(0xFF303030)
    val mtBarContent = Color.White
    val paneBg = MaterialTheme.colorScheme.background
    val paneBorderColor = MtAccentBlue
    val bottomBarBg = MaterialTheme.colorScheme.surface
    val bottomIconTint = MaterialTheme.colorScheme.onSurface

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(paneBg)
    ) {
        // MT Manager Top AppBar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(mtBarBg)
                .statusBarsPadding()
                .height(54.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onOpenMenu) {
                Icon(Icons.Rounded.Menu, contentDescription = "Menu", tint = mtBarContent)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable { showGoToPathDialog = true }
                    .padding(horizontal = 4.dp)
            ) {
                Text(
                    text = activeDir.absolutePath.let { if (it.endsWith("/")) it else "$it/" },
                    color = mtBarContent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Folders: $folderCount  Files: $fileCount  Disk: $diskLabel",
                    color = Color(0xFFBDBDBD),
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box {
                IconButton(onClick = { showOverflowMenu = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "More", tint = mtBarContent)
                }
                DropdownMenu(
                    expanded = showOverflowMenu,
                    onDismissRequest = { showOverflowMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Refresh") },
                        leadingIcon = { Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(20.dp)) },
                        onClick = { showOverflowMenu = false; refreshTick++ }
                    )
                    DropdownMenuItem(
                        text = { Text("Search") },
                        leadingIcon = { Icon(Icons.Rounded.Search, null, modifier = Modifier.size(20.dp)) },
                        onClick = { showOverflowMenu = false; showSearchBar = !showSearchBar; if (!showSearchBar) searchQuery = "" }
                    )
                    DropdownMenuItem(
                        text = { Text("Select all") },
                        leadingIcon = { Icon(Icons.Rounded.SelectAll, null, modifier = Modifier.size(20.dp)) },
                        onClick = {
                            showOverflowMenu = false
                            val all = activeItems.map { it.path }.toSet()
                            if (activePane == 0) leftSelected = all else rightSelected = all
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Filter (${activeFilter.label})") },
                        leadingIcon = { Icon(Icons.Rounded.FilterAlt, null, modifier = Modifier.size(20.dp)) },
                        onClick = { showOverflowMenu = false; showFilterDialog = true }
                    )
                    DropdownMenuItem(
                        text = { Text("Sort (${activeSort.label})") },
                        leadingIcon = { Icon(Icons.Rounded.Sort, null, modifier = Modifier.size(20.dp)) },
                        onClick = { showOverflowMenu = false; showSortDialog = true }
                    )
                    DropdownMenuItem(
                        text = { Text("Open terminal") },
                        leadingIcon = { Icon(Icons.Rounded.Terminal, null, modifier = Modifier.size(20.dp)) },
                        onClick = { showOverflowMenu = false; onOpenTerminal(activeDir) }
                    )
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Text("Hidden files", modifier = Modifier.weight(1f))
                                Checkbox(
                                    checked = showHidden,
                                    onCheckedChange = null,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        },
                        leadingIcon = { Icon(Icons.Rounded.Visibility, null, modifier = Modifier.size(20.dp)) },
                        onClick = { showOverflowMenu = false; onToggleHidden(!showHidden) }
                    )
                    DropdownMenuItem(
                        text = { Text("Add to bookmarks") },
                        leadingIcon = { Icon(Icons.Rounded.BookmarkAdd, null, modifier = Modifier.size(20.dp)) },
                        onClick = {
                            showOverflowMenu = false
                            prefs.addBookmark(activeDir.absolutePath)
                            onMessage("Bookmarked: ${activeDir.name}")
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Set as Home") },
                        leadingIcon = { Icon(Icons.Rounded.Home, null, modifier = Modifier.size(20.dp)) },
                        onClick = {
                            showOverflowMenu = false
                            if (activePane == 0) prefs.leftHomePath = activeDir.absolutePath
                            else prefs.rightHomePath = activeDir.absolutePath
                            onMessage("Home set for ${if (activePane == 0) "Left" else "Right"} pane")
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Preferences") },
                        leadingIcon = { Icon(Icons.Rounded.Settings, null, modifier = Modifier.size(20.dp)) },
                        onClick = { showOverflowMenu = false; onOpenPreferences() }
                    )
                    DropdownMenuItem(
                        text = { Text("Exit") },
                        leadingIcon = { Icon(Icons.Rounded.ExitToApp, null, modifier = Modifier.size(20.dp)) },
                        onClick = { showOverflowMenu = false; onExit() }
                    )
                }
            }
        }

        // Optional inline live search bar
        if (showSearchBar) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text("Filter active pane...", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp),
                        cursorBrush = SolidColor(MtAccentBlue),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                IconButton(onClick = { showSearchBar = false; searchQuery = "" }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(18.dp))
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }

        // Optional multi-select action bar
        if (activeSelected.isNotEmpty()) {
            val selectedFiles = activeSelected.map { File(it) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MtAccentBlue.copy(alpha = 0.16f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("${activeSelected.size} sel", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MtAccentBlue, modifier = Modifier.padding(end = 6.dp))
                TextButton(onClick = {
                    scope.launch(Dispatchers.IO) {
                        var ok = 0
                        selectedFiles.forEach { if (storage.copyItem(it, otherDir).isSuccess) ok++ }
                        if (activePane == 0) leftSelected = emptySet() else rightSelected = emptySet()
                        refreshTick++
                        onMessage("Copied $ok item(s) to ${otherDir.name}")
                    }
                }) { Text("Copy →", fontSize = 12.sp) }
                TextButton(onClick = {
                    scope.launch(Dispatchers.IO) {
                        var ok = 0
                        selectedFiles.forEach { if (storage.moveItem(it, otherDir).isSuccess) ok++ }
                        if (activePane == 0) leftSelected = emptySet() else rightSelected = emptySet()
                        refreshTick++
                        onMessage("Moved $ok item(s) to ${otherDir.name}")
                    }
                }) { Text("Move →", fontSize = 12.sp) }
                TextButton(onClick = {
                    val zipName = if (selectedFiles.size == 1) "${selectedFiles.first().nameWithoutExtension}.zip" else "archive_${System.currentTimeMillis() % 10000}.zip"
                    onCreateZip(selectedFiles, activeDir, zipName)
                    if (activePane == 0) leftSelected = emptySet() else rightSelected = emptySet()
                    refreshTick++
                }) { Text("ZIP", fontSize = 12.sp) }
                TextButton(onClick = { deleteConfirmFiles = selectedFiles }) {
                    Text("Del", fontSize = 12.sp, color = Color(0xFFF44747))
                }
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = { if (activePane == 0) leftSelected = emptySet() else rightSelected = emptySet() },
                    modifier = Modifier.size(28.dp)
                ) { Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp)) }
            }
            HorizontalDivider(color = MtAccentBlue.copy(alpha = 0.4f))
        }

        // Exact 50/50 Side-by-Side Dual Pane Body
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            MtSidePane(
                dir = leftDir,
                items = leftItems,
                isActive = activePane == 0,
                selectedPaths = leftSelected,
                accentColor = paneBorderColor,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onActivate = { activePane = 0 },
                onParent = { leftDir.parentFile?.let { navigatePane(0, it) } },
                onItemClick = { item ->
                    activePane = 0
                    if (leftSelected.isNotEmpty()) {
                        leftSelected = if (item.path in leftSelected) leftSelected - item.path else leftSelected + item.path
                    } else if (item.isDirectory) {
                        navigatePane(0, item.toFile())
                    } else {
                        onOpenFile(item.toFile())
                    }
                },
                onItemLongClick = { item ->
                    activePane = 0
                    actionTarget = item
                }
            )
            VerticalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            MtSidePane(
                dir = rightDir,
                items = rightItems,
                isActive = activePane == 1,
                selectedPaths = rightSelected,
                accentColor = paneBorderColor,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onActivate = { activePane = 1 },
                onParent = { rightDir.parentFile?.let { navigatePane(1, it) } },
                onItemClick = { item ->
                    activePane = 1
                    if (rightSelected.isNotEmpty()) {
                        rightSelected = if (item.path in rightSelected) rightSelected - item.path else rightSelected + item.path
                    } else if (item.isDirectory) {
                        navigatePane(1, item.toFile())
                    } else {
                        onOpenFile(item.toFile())
                    }
                },
                onItemLongClick = { item ->
                    activePane = 1
                    actionTarget = item
                }
            )
        }

        // Exact MT Manager 5-Icon Bottom Toolbar
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(bottomBarBg)
                .navigationBarsPadding()
                .height(48.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    val backStack = if (activePane == 0) leftBackStack else rightBackStack
                    val fwdStack = if (activePane == 0) leftFwdStack else rightFwdStack
                    if (backStack.isNotEmpty()) {
                        val prev = backStack.removeAt(backStack.lastIndex)
                        fwdStack.add(activeDir.absolutePath)
                        navigatePane(activePane, File(prev), recordBack = false)
                    } else {
                        activeDir.parentFile?.let { navigatePane(activePane, it) }
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = bottomIconTint, modifier = Modifier.size(22.dp))
            }
            IconButton(
                onClick = {
                    val backStack = if (activePane == 0) leftBackStack else rightBackStack
                    val fwdStack = if (activePane == 0) leftFwdStack else rightFwdStack
                    if (fwdStack.isNotEmpty()) {
                        val next = fwdStack.removeAt(fwdStack.lastIndex)
                        backStack.add(activeDir.absolutePath)
                        navigatePane(activePane, File(next), recordBack = false)
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                val canFwd = if (activePane == 0) leftFwdStack.isNotEmpty() else rightFwdStack.isNotEmpty()
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Forward",
                    tint = if (canFwd) bottomIconTint else bottomIconTint.copy(alpha = 0.35f),
                    modifier = Modifier.size(22.dp)
                )
            }
            IconButton(
                onClick = { showCreateDialog = true },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Create", tint = bottomIconTint, modifier = Modifier.size(26.dp))
            }
            IconButton(
                onClick = {
                    val other = if (activePane == 0) 1 else 0
                    navigatePane(other, activeDir)
                    onMessage("Synced both panes to ${activeDir.name}")
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.SyncAlt, contentDescription = "Sync Panes", tint = bottomIconTint, modifier = Modifier.size(22.dp))
            }
            IconButton(
                onClick = {
                    activeDir.parentFile?.let { navigatePane(activePane, it) }
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Parent", tint = bottomIconTint, modifier = Modifier.size(22.dp))
            }
        }
    }

    // Long-press MT Floating Dialog Menu
    actionTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { actionTarget = null },
            title = {
                Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    val actions = listOf(
                        "Open" to {
                            if (item.isDirectory) navigatePane(activePane, item.toFile()) else onOpenFile(item.toFile())
                        },
                        "Copy to other pane →" to {
                            scope.launch(Dispatchers.IO) {
                                storage.copyItem(item.toFile(), otherDir)
                                    .onSuccess { onMessage("Copied to ${otherDir.name}") }
                                    .onFailure { onMessage(it.message ?: "Copy failed") }
                                refreshTick++
                            }
                        },
                        "Move to other pane →" to {
                            scope.launch(Dispatchers.IO) {
                                storage.moveItem(item.toFile(), otherDir)
                                    .onSuccess { onMessage("Moved to ${otherDir.name}") }
                                    .onFailure { onMessage(it.message ?: "Move failed") }
                                refreshTick++
                            }
                        },
                        "Select item" to {
                            if (activePane == 0) leftSelected = leftSelected + item.path
                            else rightSelected = rightSelected + item.path
                        },
                        "Rename" to { renameTarget = item },
                        "Compress to ZIP" to {
                            onCreateZip(listOf(item.toFile()), activeDir, "${item.name.substringBeforeLast('.')}.zip")
                            refreshTick++
                        },
                        "Permissions (rwx)" to { permsTarget = item },
                        "Checksum (MD5 / SHA-256)" to {
                            if (!item.isDirectory) hashTarget = item.toFile() else onMessage("Select a file for checksum")
                        },
                        "Properties" to { propsTarget = item },
                        "Delete" to { deleteConfirmFiles = listOf(item.toFile()) }
                    )
                    actions.forEach { (label, run) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { actionTarget = null; run() }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (label == "Delete") Color(0xFFF44747) else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { actionTarget = null }) { Text("Close") }
            }
        )
    }

    // Create New (+) Dialog
    if (showCreateDialog) {
        var newName by remember { mutableStateOf("") }
        var isFolder by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create in ${activeDir.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { isFolder = true }) {
                            Text(if (isFolder) "• Folder" else "Folder", color = if (isFolder) MtAccentBlue else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { isFolder = false }) {
                            Text(if (!isFolder) "• File / Code" else "File / Code", color = if (!isFolder) MtAccentBlue else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        singleLine = true,
                        label = { Text(if (isFolder) "Folder name" else "File name (e.g. index.html)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { showCreateDialog = false; onImportFiles() }) { Text("Import Files") }
                        TextButton(onClick = { showCreateDialog = false; onImportFolder() }) { Text("Import Folder") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val trimmed = newName.trim()
                    if (trimmed.isNotEmpty()) {
                        scope.launch(Dispatchers.IO) {
                            val target = File(activeDir, trimmed)
                            val ok = if (isFolder) target.mkdirs() else runCatching {
                                target.parentFile?.mkdirs()
                                target.createNewFile()
                            }.getOrDefault(false)
                            refreshTick++
                            withContext(Dispatchers.Main) {
                                onMessage(if (ok) "Created $trimmed" else "Could not create $trimmed")
                                if (ok && !isFolder) onOpenFile(target)
                            }
                        }
                    }
                    showCreateDialog = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Go to Path Dialog
    if (showGoToPathDialog) {
        var pathInput by remember { mutableStateOf(activeDir.absolutePath) }
        AlertDialog(
            onDismissRequest = { showGoToPathDialog = false },
            title = { Text("Go to path") },
            text = {
                OutlinedTextField(
                    value = pathInput,
                    onValueChange = { pathInput = it },
                    singleLine = true,
                    label = { Text("Directory path") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    navigatePane(activePane, File(pathInput.trim()))
                    showGoToPathDialog = false
                }) { Text("Go") }
            },
            dismissButton = {
                TextButton(onClick = { showGoToPathDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Rename Dialog
    renameTarget?.let { item ->
        var newName by remember { mutableStateOf(item.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename") },
            text = {
                OutlinedTextField(value = newName, onValueChange = { newName = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(onClick = {
                    val trimmed = newName.trim()
                    if (trimmed.isNotEmpty() && trimmed != item.name) {
                        scope.launch(Dispatchers.IO) {
                            storage.renameItem(item.toFile(), trimmed)
                                .onSuccess { onMessage("Renamed to $trimmed") }
                                .onFailure { onMessage(it.message ?: "Rename failed") }
                            refreshTick++
                        }
                    }
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    // Delete Confirm Dialog
    deleteConfirmFiles?.let { files ->
        AlertDialog(
            onDismissRequest = { deleteConfirmFiles = null },
            title = { Text("Delete ${files.size} item(s)?") },
            text = { Text(if (files.size == 1) files.first().name else "Selected items will be moved to Trash.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch(Dispatchers.IO) {
                        var ok = 0
                        files.forEach { if (storage.moveToTrash(it).isSuccess) ok++ }
                        if (activePane == 0) leftSelected = emptySet() else rightSelected = emptySet()
                        refreshTick++
                        onMessage("Deleted $ok item(s)")
                    }
                    deleteConfirmFiles = null
                }) { Text("Delete", color = Color(0xFFF44747)) }
            },
            dismissButton = { TextButton(onClick = { deleteConfirmFiles = null }) { Text("Cancel") } }
        )
    }

    // Filter Dialog
    if (showFilterDialog) {
        AlertDialog(
            onDismissRequest = { showFilterDialog = false },
            title = { Text("Filter active pane") },
            text = {
                Column {
                    MtFilter.entries.forEach { f ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { activeFilter = f; showFilterDialog = false }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (activeFilter == f) "• ${f.label}" else f.label, color = if (activeFilter == f) MtAccentBlue else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showFilterDialog = false }) { Text("Close") } }
        )
    }

    // Sort Dialog
    if (showSortDialog) {
        AlertDialog(
            onDismissRequest = { showSortDialog = false },
            title = { Text("Sort order") },
            text = {
                Column {
                    MtSort.entries.forEach { s ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { activeSort = s; showSortDialog = false }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (activeSort == s) "• ${s.label}" else s.label, color = if (activeSort == s) MtAccentBlue else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSortDialog = false }) { Text("Close") } }
        )
    }

    // Properties Dialog
    propsTarget?.let { item ->
        val f = item.toFile()
        val permStr = remember(f.absolutePath) { PermissionsUtils.rwxOf(f) }
        AlertDialog(
            onDismissRequest = { propsTarget = null },
            title = { Text("Properties") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Name: ${item.name}", style = MaterialTheme.typography.bodySmall)
                    Text("Path: ${item.path}", style = MaterialTheme.typography.bodySmall)
                    Text("Size: ${if (item.isDirectory) "${item.childCount} items" else FormatUtils.formatSize(item.sizeBytes)}", style = MaterialTheme.typography.bodySmall)
                    Text("Modified: ${formatMtDate(item.lastModified)}", style = MaterialTheme.typography.bodySmall)
                    Text("Permissions: $permStr", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { propsTarget = null }) { Text("OK") } }
        )
    }

    // Permissions Dialog (editable chmod)
    permsTarget?.let { item ->
        val f = item.toFile()
        val rwx = remember(f.absolutePath) { PermissionsUtils.rwxOf(f) }
        var r by remember(f.absolutePath) { mutableStateOf(f.canRead()) }
        var w by remember(f.absolutePath) { mutableStateOf(f.canWrite()) }
        var x by remember(f.absolutePath) { mutableStateOf(f.canExecute()) }
        AlertDialog(
            onDismissRequest = { permsTarget = null },
            title = { Text("Permissions") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(item.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Current: $rwx", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = r, onCheckedChange = { r = it })
                        Text("Read (r)")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = w, onCheckedChange = { w = it })
                        Text("Write (w)")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = x, onCheckedChange = { x = it })
                        Text("Execute (x)")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val ok = PermissionsUtils.applyBasic(f, r, w, x)
                    onMessage(if (ok) "Permissions updated" else "Permission change restricted by Android")
                    refreshTick++
                    permsTarget = null
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { permsTarget = null }) { Text("Cancel") } }
        )
    }

    // Checksum Dialog
    hashTarget?.let { f ->
        MultiHashVerifierDialog(file = f, onDismiss = { hashTarget = null })
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MtSidePane(
    dir: File,
    items: List<DriveItem>,
    isActive: Boolean,
    selectedPaths: Set<String>,
    accentColor: Color,
    modifier: Modifier,
    onActivate: () -> Unit,
    onParent: () -> Unit,
    onItemClick: (DriveItem) -> Unit,
    onItemLongClick: (DriveItem) -> Unit
) {
    Column(
        modifier = modifier
            .background(if (isActive) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.surface.copy(alpha = 0.6f))
            .clickable { onActivate() }
    ) {
        // Thin active-pane accent line at the very top (real MT Manager cue)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(if (isActive) accentColor else Color.Transparent)
        )

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            // Parent ".." row
            if (dir.parentFile != null && dir.parentFile!!.canRead()) {
                item(key = "__parent__") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clickable { onActivate(); onParent() }
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF2B2B2B)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Folder, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("..", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                }
            }

            if (items.isEmpty()) {
                item(key = "__empty__") {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text("Empty", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                items(items, key = { it.path }) { item ->
                    val isSel = item.path in selectedPaths
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .background(if (isSel) accentColor.copy(alpha = 0.22f) else Color.Transparent)
                            .combinedClickable(
                                onClick = { onItemClick(item) },
                                onLongClick = { onItemLongClick(item) }
                            )
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (item.isDirectory) Color(0xFF2B2B2B) else Color(0xFF34373B)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (item.isDirectory) {
                                Icon(Icons.Rounded.Folder, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                            } else {
                                SvgIcon(
                                    resId = iconForItem(item),
                                    tint = tintForItem(item),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 14.sp
                            )
                            Text(
                                text = if (item.isDirectory) {
                                    formatMtDate(item.lastModified)
                                } else {
                                    "${formatMtDate(item.lastModified)}  ${FormatUtils.formatSize(item.sizeBytes)}"
                                },
                                fontSize = 9.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 11.sp
                            )
                        }
                        if (isSel) {
                            Icon(Icons.Rounded.CheckBox, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                }
            }
        }
    }
}

private val mtDateFmt = SimpleDateFormat("yy-MM-dd HH:mm", Locale.US)

private fun formatMtDate(ms: Long): String {
    if (ms <= 0L) return "--"
    return mtDateFmt.format(Date(ms))
}

private fun formatCompactGb(bytes: Long): String {
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    return if (gb >= 1.0) String.format(Locale.US, "%.2fG", gb)
    else {
        val mb = bytes / (1024.0 * 1024.0)
        String.format(Locale.US, "%.0fM", mb)
    }
}
