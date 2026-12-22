package com.localdrive.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.localdrive.app.data.model.AppTab
import com.localdrive.app.data.model.ConflictPolicy
import com.localdrive.app.data.model.DriveItem
import com.localdrive.app.data.model.FileCategory
import com.localdrive.app.data.model.SortField
import com.localdrive.app.data.model.StorageSource
import com.localdrive.app.ui.DrawerSection
import com.localdrive.app.ui.MainViewModel
import com.localdrive.app.ui.components.DetailsDialog
import com.localdrive.app.ui.components.DriveItemCard
import com.localdrive.app.ui.components.DriveItemRow
import com.localdrive.app.ui.components.EmptyStateView
import com.localdrive.app.ui.components.FileActionBottomSheet
import com.localdrive.app.ui.components.FileGridShimmer
import com.localdrive.app.ui.components.FileListShimmer
import com.localdrive.app.ui.components.NewCodeFileDialog
import com.localdrive.app.ui.components.SvgIcon
import com.localdrive.app.ui.components.TagDialog
import com.localdrive.app.ui.components.TextInputDialog
import com.localdrive.app.ui.screens.DuplicateFinderScreen
import com.localdrive.app.ui.screens.EncryptedVaultScreen
import com.localdrive.app.ui.screens.LocalhostPreviewScreen
import com.localdrive.app.ui.screens.ApkExtractorScreen
import com.localdrive.app.ui.screens.MtDevUtilsScreen
import com.localdrive.app.ui.screens.MtDualPaneScreen
import com.localdrive.app.ui.screens.MtGrepSearchScreen
import com.localdrive.app.ui.screens.MtShellRunnerScreen
import com.localdrive.app.ui.screens.OnboardingScreen
import com.localdrive.app.ui.screens.PinLockScreen
import com.localdrive.app.ui.screens.SettingsScreen
import com.localdrive.app.ui.screens.UniversalViewerScreen
import com.localdrive.app.ui.screens.WifiTransferScreen
import com.localdrive.app.ui.theme.DriveBlue
import com.localdrive.app.ui.theme.DriveGreen
import com.localdrive.app.ui.theme.DriveOrange
import com.localdrive.app.ui.theme.DriveRed
import com.localdrive.app.ui.theme.DriveYellow
import com.localdrive.app.ui.theme.LocalDriveTheme
import com.localdrive.app.util.FormatUtils
import android.app.Activity
import android.os.StatFs
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.vector.ImageVector
import java.util.Locale
import androidx.compose.material3.Icon
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : AppCompatActivity() {
    private var incomingUriState = androidx.compose.runtime.mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
        enableEdgeToEdge()
        setContent {
            val vm: MainViewModel = viewModel()
            val state by vm.ui.collectAsState()
            val incomingUri by incomingUriState
            LaunchedEffect(incomingUri) {
                incomingUri?.let { uri ->
                    vm.importAndOpenExternalUri(uri)
                    incomingUriState.value = null
                }
            }
            LocalDriveTheme(themeMode = state.themeMode, dynamicColor = state.dynamicColor) {
                LocalDriveRoot(
                    vm = vm,
                    onRequestBiometric = { promptBiometric { vm.unlockApp() } }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val uri: Uri? = when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            else -> null
        }
        if (uri != null) incomingUriState.value = uri
    }

    private fun promptBiometric(onSuccess: () -> Unit) {
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock LocalDrive")
            .setSubtitle("Verify your identity to access offline files")
            .setNegativeButtonText("Use PIN")
            .build()
        prompt.authenticate(info)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocalDriveRoot(
    vm: MainViewModel,
    onRequestBiometric: () -> Unit
) {
    val context = LocalContext.current
    val state by vm.ui.collectAsState()
    val items by vm.filteredItems.collectAsState()
    val starred by vm.starredItems.collectAsState()
    val trash by vm.trashItems.collectAsState()
    val recent by vm.recentItems.collectAsState()
    val tags by vm.tags.collectAsState()
    val serverState by vm.serverState.collectAsState()

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHost = remember { SnackbarHostState() }

    var actionItem by remember { mutableStateOf<DriveItem?>(null) }
    var mtJumpRequest by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var renameItem by remember { mutableStateOf<DriveItem?>(null) }
    var detailsItem by remember { mutableStateOf<DriveItem?>(null) }
    var detailsSha by remember { mutableStateOf("") }
    var tagItem by remember { mutableStateOf<DriveItem?>(null) }
    var showNewFolder by remember { mutableStateOf(false) }
    var showNewCodeFile by remember { mutableStateOf(false) }
    var showFabMenu by remember { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }
    var showCompressDialog by remember { mutableStateOf<List<File>?>(null) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        vm.importUris(uris)
    }
    val importFolderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.importFolderTree(uri)
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val lifecycleOwner = LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vm.refreshAll()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(state.snackbarMessage) {
        state.snackbarMessage?.let { msg ->
            snackbarHost.showSnackbar(msg)
            vm.clearMessage()
        }
    }

    LaunchedEffect(detailsItem) {
        val target = detailsItem
        detailsSha = if (target != null && !target.isDirectory) vm.computeSha256(target.toFile()) else ""
    }

    // Priority overlays
    if (state.showOnboarding) {
        OnboardingScreen(onFinish = { vm.completeOnboarding() })
        return
    }
    if (state.isLocked) {
        PinLockScreen(
            biometricEnabled = state.biometricEnabled,
            verifyPin = { vm.prefs.verifyPin(it) },
            onUnlock = { vm.unlockApp() },
            onRequestBiometric = onRequestBiometric
        )
        return
    }
    if (state.localhostUrl != null) {
        LocalhostPreviewScreen(
            url = state.localhostUrl!!,
            title = state.localhostTitle,
            onClose = { vm.closeLocalhostPreview() }
        )
        return
    }
    if (state.previewFile != null) {
        UniversalViewerScreen(
            file = state.previewFile!!,
            onClose = { vm.closePreview() },
            onRunLocalhost = { vm.runOnLocalhost(it) },
            onExtractArchive = { arc, dest, entries, policy -> vm.extractArchive(arc, dest, entries, policy) },
            listArchiveEntries = { vm.listArchiveEntries(it) },
            onSaved = { vm.showMessage(it) }
        )
        return
    }

    BackHandler(enabled = state.activeDrawerSection != DrawerSection.MT_DUAL_PANE && (state.selectedPaths.isNotEmpty() || state.activeDrawerSection != DrawerSection.NONE || state.activeTab == AppTab.FILES)) {
        when {
            state.selectedPaths.isNotEmpty() -> vm.clearSelection()
            state.activeDrawerSection != DrawerSection.NONE -> vm.openDrawerSection(DrawerSection.MT_DUAL_PANE)
            state.activeTab == AppTab.FILES -> if (!vm.navigateUp()) vm.openDrawerSection(DrawerSection.MT_DUAL_PANE)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.width(300.dp)
            ) {
                var localExpanded by remember { mutableStateOf(true) }
                var toolsExpanded by remember { mutableStateOf(true) }
                val bookmarks = remember(state.snackbarMessage, drawerState.isOpen) { vm.prefs.bookmarks.toList().sorted() }

                val rootStat = remember(drawerState.isOpen) {
                    runCatching {
                        val sf = StatFs("/")
                        val total = sf.blockCountLong * sf.blockSizeLong
                        val avail = sf.availableBlocksLong * sf.blockSizeLong
                        Triple((total - avail).coerceAtLeast(0L), avail, if (total > 0) ((total - avail).toFloat() / total.toFloat()) else 0f)
                    }.getOrDefault(Triple(0L, 0L, 0f))
                }
                val sdStat = remember(drawerState.isOpen) {
                    runCatching {
                        val sf = StatFs(vm.storage.deviceRoot.absolutePath)
                        val total = sf.blockCountLong * sf.blockSizeLong
                        val avail = sf.availableBlocksLong * sf.blockSizeLong
                        Triple((total - avail).coerceAtLeast(0L), avail, if (total > 0) ((total - avail).toFloat() / total.toFloat()) else 0f)
                    }.getOrDefault(Triple(0L, 0L, 0f))
                }

                // MT Drawer Header (matching screenshot)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF303030))
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Android, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("LocalDrive", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                        Text("MT Manager v3.1", color = Color(0xFFBDBDBD), fontSize = 11.5.sp)
                    }
                    IconButton(onClick = {
                        val next = if (state.themeMode == "DARK") "LIGHT" else "DARK"
                        vm.setDynamicColor(false)
                        vm.setThemeMode(next)
                        vm.showMessage("Theme: $next")
                    }) {
                        Icon(
                            if (state.themeMode == "DARK") Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Toggle theme",
                            tint = Color.White
                        )
                    }
                    IconButton(onClick = {
                        scope.launch { drawerState.close() }
                        vm.openDrawerSection(DrawerSection.SETTINGS)
                    }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Settings", tint = Color.White)
                    }
                }

                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    // Local Section
                    item {
                        MtDrawerSectionHeader("Local", localExpanded) { localExpanded = !localExpanded }
                    }
                    if (localExpanded) {
                        item {
                            MtDrawerStorageRow(
                                icon = Icons.Rounded.Storage,
                                title = "Offline Vault Storage",
                                usedBytes = rootStat.first,
                                availBytes = rootStat.second,
                                fraction = rootStat.third,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    vm.openDrawerSection(DrawerSection.MT_DUAL_PANE)
                                    mtJumpRequest = 0 to vm.storage.vaultRoot.absolutePath
                                }
                            )
                        }
                        item {
                            MtDrawerStorageRow(
                                icon = Icons.Rounded.SdStorage,
                                title = "Storage Directory",
                                usedBytes = sdStat.first,
                                availBytes = sdStat.second,
                                fraction = sdStat.third,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    vm.openDrawerSection(DrawerSection.MT_DUAL_PANE)
                                    mtJumpRequest = 1 to vm.storage.deviceRoot.absolutePath
                                }
                            )
                        }
                        if (bookmarks.isNotEmpty()) {
                            items(bookmarks) { bm ->
                                MtDrawerToolRow(
                                    icon = Icons.Rounded.Bookmark,
                                    label = File(bm).name.ifBlank { bm },
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        vm.openDrawerSection(DrawerSection.MT_DUAL_PANE)
                                        mtJumpRequest = 0 to bm
                                    }
                                )
                            }
                        }
                    }

                    // Tools Section
                    item {
                        MtDrawerSectionHeader("Tools", toolsExpanded) { toolsExpanded = !toolsExpanded }
                    }
                    if (toolsExpanded) {
                        item {
                            MtDrawerToolRow(Icons.Rounded.Extension, "Dual-Pane Explorer") {
                                scope.launch { drawerState.close() }
                                vm.openDrawerSection(DrawerSection.MT_DUAL_PANE)
                            }
                        }
                        item {
                            MtDrawerToolRow(Icons.Rounded.Android, "Extract APK") {
                                scope.launch { drawerState.close() }
                                vm.openDrawerSection(DrawerSection.APK_EXTRACTOR)
                            }
                        }
                        item {
                            MtDrawerToolRow(Icons.Rounded.Wifi, "Remote Management") {
                                scope.launch { drawerState.close() }
                                vm.openDrawerSection(DrawerSection.WIFI_TRANSFER)
                            }
                        }
                        item {
                            MtDrawerToolRow(Icons.Rounded.Colorize, "Dev Utils & Color Picker") {
                                scope.launch { drawerState.close() }
                                vm.openDrawerSection(DrawerSection.DEV_UTILS)
                            }
                        }
                        item {
                            MtDrawerToolRow(Icons.Rounded.Search, "Grep / Content Search") {
                                scope.launch { drawerState.close() }
                                vm.openDrawerSection(DrawerSection.GREP_SEARCH)
                            }
                        }
                        item {
                            MtDrawerToolRow(Icons.Rounded.Terminal, "Terminal Simulator") {
                                scope.launch { drawerState.close() }
                                vm.openDrawerSection(DrawerSection.SHELL_RUNNER)
                            }
                        }
                        item {
                            MtDrawerToolRow(Icons.Rounded.Lock, "Encrypted Vault") {
                                scope.launch { drawerState.close() }
                                vm.openDrawerSection(DrawerSection.ENCRYPTED_VAULT)
                            }
                        }
                        item {
                            MtDrawerToolRow(Icons.Rounded.ContentCopy, "Duplicate Finder") {
                                scope.launch { drawerState.close() }
                                vm.openDrawerSection(DrawerSection.DUPLICATES)
                            }
                        }
                        item {
                            MtDrawerToolRow(Icons.Rounded.Settings, "Preferences") {
                                scope.launch { drawerState.close() }
                                vm.openDrawerSection(DrawerSection.SETTINGS)
                            }
                        }
                    }
                }
            }
        }
    ) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHost) },
            topBar = {
                if (state.activeDrawerSection != DrawerSection.MT_DUAL_PANE) {
                if (state.selectedPaths.isNotEmpty()) {
                    TopAppBar(
                        navigationIcon = {
                            IconButton(onClick = { vm.clearSelection() }) { SvgIcon(R.drawable.ic_close) }
                        },
                        title = { Text("${state.selectedPaths.size} selected") },
                        actions = {
                            IconButton(onClick = { vm.selectAllVisible() }) { SvgIcon(R.drawable.ic_check) }
                            IconButton(onClick = { vm.stageMoveOrCopy(state.selectedPaths.toList(), isCopy = false) }) { SvgIcon(R.drawable.ic_move) }
                            IconButton(onClick = { vm.stageMoveOrCopy(state.selectedPaths.toList(), isCopy = true) }) { SvgIcon(R.drawable.ic_copy) }
                            IconButton(onClick = {
                                showCompressDialog = state.selectedPaths.map { File(it) }
                            }) { SvgIcon(R.drawable.ic_archive) }
                            IconButton(onClick = { vm.moveSelectedToTrash() }) { SvgIcon(R.drawable.ic_trash, tint = DriveRed) }
                        }
                    )
                } else if (state.activeDrawerSection != DrawerSection.NONE) {
                    TopAppBar(
                        navigationIcon = {
                            IconButton(onClick = { vm.closeDrawerSection() }) { SvgIcon(R.drawable.ic_back) }
                        },
                        title = {
                            Text(
                                when (state.activeDrawerSection) {
                                    DrawerSection.MT_DUAL_PANE -> "MT Dual-Pane"
                                    DrawerSection.APK_EXTRACTOR -> "APK Extractor"
                                    DrawerSection.GREP_SEARCH -> "Grep Search"
                                    DrawerSection.SHELL_RUNNER -> "Shell Runner"
                                    DrawerSection.DEV_UTILS -> "Dev Utils"
                                    DrawerSection.ENCRYPTED_VAULT -> "Encrypted Vault"
                                    DrawerSection.DUPLICATES -> "Duplicate Finder"
                                    DrawerSection.WIFI_TRANSFER -> "Wi-Fi Transfer"
                                    DrawerSection.SETTINGS -> "Settings"
                                    else -> "LocalDrive"
                                }
                            )
                        }
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background)
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(25.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            tonalElevation = 1.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    SvgIcon(R.drawable.ic_menu, modifier = Modifier.size(22.dp))
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 4.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (state.searchQuery.isEmpty()) {
                                        Text(
                                            text = "Search in LocalDrive",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = state.searchQuery,
                                        onValueChange = { vm.setSearch(it) },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (state.searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { vm.setSearch("") },
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        SvgIcon(R.drawable.ic_close, modifier = Modifier.size(18.dp))
                                    }
                                }
                                IconButton(
                                    onClick = { vm.toggleGridView() },
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    SvgIcon(
                                        if (state.isGridView) R.drawable.ic_list else R.drawable.ic_grid,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                }
            },
            bottomBar = {
                if (state.activeDrawerSection != DrawerSection.MT_DUAL_PANE) {
                if (state.activeDrawerSection == DrawerSection.NONE) {
                    NavigationBar {
                        listOf(
                            Triple(AppTab.HOME, "Home", R.drawable.ic_home),
                            Triple(AppTab.FILES, "Files", R.drawable.ic_folder),
                            Triple(AppTab.STARRED, "Starred", R.drawable.ic_star),
                            Triple(AppTab.TRASH, "Trash", R.drawable.ic_trash)
                        ).forEach { (tab, label, icon) ->
                            NavigationBarItem(
                                selected = state.activeTab == tab,
                                onClick = { vm.setTab(tab) },
                                icon = { SvgIcon(icon, modifier = Modifier.size(21.dp), tint = if (state.activeTab == tab) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
                }
            },
            floatingActionButton = {
                if (state.activeDrawerSection != DrawerSection.MT_DUAL_PANE) {
                if (state.activeDrawerSection == DrawerSection.NONE && state.activeTab != AppTab.TRASH) {
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AnimatedVisibility(visible = showFabMenu) {
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                FabMiniRow("New Folder", R.drawable.ic_folder) { showFabMenu = false; showNewFolder = true }
                                FabMiniRow("New Code / HTML", R.drawable.ic_code) { showFabMenu = false; showNewCodeFile = true }
                                FabMiniRow("Import Files", R.drawable.ic_upload) { showFabMenu = false; importLauncher.launch(arrayOf("*/*")) }
                                FabMiniRow("Import Folder", R.drawable.ic_folder_filled) { showFabMenu = false; importFolderLauncher.launch(null) }
                                FabMiniRow("Run Localhost", R.drawable.ic_globe) { showFabMenu = false; vm.runOnLocalhost(File(state.currentDirPath)) }
                            }
                        }
                        FloatingActionButton(
                            onClick = { showFabMenu = !showFabMenu },
                            shape = RoundedCornerShape(18.dp),
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ) {
                            SvgIcon(if (showFabMenu) R.drawable.ic_close else R.drawable.ic_add, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
                }
            }
        ) { innerPadding ->
            Column(modifier = Modifier.fillMaxSize().then(if (state.activeDrawerSection == DrawerSection.MT_DUAL_PANE) Modifier else Modifier.padding(innerPadding))) {
                // Active Move/Copy clipboard bar
                if (state.moveClipboardPaths.isNotEmpty()) {
                    Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${state.moveClipboardPaths.size} item(s) ready to ${if (state.isCopyClipboard) "copy" else "move"}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Row {
                                TextButton(onClick = { vm.clearClipboard() }) { Text("Cancel") }
                                Button(onClick = { vm.pasteClipboardHere() }) { Text("Paste Here") }
                            }
                        }
                    }
                }

                // Active Archive Progress bar
                if (state.progress.active) {
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(state.progress.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                TextButton(onClick = { vm.cancelArchiveJob() }) { Text("Cancel") }
                            }
                            LinearProgressIndicator(progress = { state.progress.progress }, modifier = Modifier.fillMaxWidth())
                            Text(state.progress.detail, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                        }
                    }
                }

                // Main Content Router
                when (state.activeDrawerSection) {
                    DrawerSection.MT_DUAL_PANE -> MtDualPaneScreen(
                        storage = vm.storage,
                        prefs = vm.prefs,
                        showHidden = state.showHidden,
                        externalJumpRequest = mtJumpRequest,
                        onJumpHandled = { mtJumpRequest = null },
                        onToggleHidden = { vm.setShowHidden(it) },
                        onOpenMenu = { scope.launch { drawerState.open() } },
                        onOpenTerminal = { dir ->
                            vm.openDrawerSection(DrawerSection.SHELL_RUNNER)
                        },
                        onOpenPreferences = { vm.openDrawerSection(DrawerSection.SETTINGS) },
                        onImportFiles = { importLauncher.launch(arrayOf("*/*")) },
                        onImportFolder = { importFolderLauncher.launch(null) },
                        onOpenFile = { vm.openFileDirect(it) },
                        onCreateZip = { files, _, name -> vm.compressToZip(files, name) },
                        onMessage = { vm.showMessage(it) },
                        onExit = { (context as? Activity)?.finish() }
                    )
                    DrawerSection.APK_EXTRACTOR -> ApkExtractorScreen(
                        destDir = File(state.currentDirPath),
                        onOpenApkAsZip = { vm.openFileDirect(it) },
                        onMessage = { vm.showMessage(it) }
                    )
                    DrawerSection.GREP_SEARCH -> MtGrepSearchScreen(
                        rootDir = File(state.currentDirPath),
                        onOpenFile = { vm.openFileDirect(it) }
                    )
                    DrawerSection.SHELL_RUNNER -> MtShellRunnerScreen(
                        workDir = File(state.currentDirPath)
                    )
                    DrawerSection.DEV_UTILS -> MtDevUtilsScreen()
                    DrawerSection.ENCRYPTED_VAULT -> EncryptedVaultScreen(
                        items = state.encryptedItems,
                        onDecrypt = { vm.decryptVaultItem(it) },
                        onDelete = { vm.moveToTrash(it) }
                    )
                    DrawerSection.DUPLICATES -> DuplicateFinderScreen(
                        groups = state.duplicateGroups,
                        isScanning = state.isScanningDuplicates,
                        scanFile = state.duplicateScanFile,
                        onScan = { vm.scanDuplicates() },
                        onCleanGroup = { vm.deleteDuplicateKeepFirst(it) }
                    )
                    DrawerSection.WIFI_TRANSFER -> WifiTransferScreen(
                        serverState = serverState,
                        onToggleServer = { vm.toggleWifiServer() }
                    )
                    DrawerSection.SETTINGS -> SettingsScreen(
                        themeMode = state.themeMode,
                        dynamicColor = state.dynamicColor,
                        showHidden = state.showHidden,
                        hasPin = state.hasPin,
                        biometricEnabled = state.biometricEnabled,
                        hasAllFilesAccess = vm.hasAllFilesAccess(),
                        onThemeMode = { vm.setThemeMode(it) },
                        onDynamicColor = { vm.setDynamicColor(it) },
                        onShowHidden = { vm.setShowHidden(it) },
                        onSetPin = { vm.setupPin(it) },
                        onDisableLock = { vm.disableAppLock() },
                        onBiometric = { vm.setBiometricEnabled(it) }
                    )
                    DrawerSection.NONE -> {
                        AnimatedContent(targetState = state.activeTab, label = "tabAnim") { tab ->
                            when (tab) {
                                AppTab.HOME -> HomeTabContent(
                                    stats = state.storageStats,
                                    recent = recent,
                                    onQuickCategory = { cat -> vm.setCategory(cat); vm.setTab(AppTab.FILES) },
                                    onOpenVault = { vm.switchSource(StorageSource.VAULT) },
                                    onOpenDevice = { vm.switchSource(StorageSource.DEVICE) },
                                    onOpenRecent = { vm.openFileDirect(File(it.path)) },
                                    onNewHtml = { showNewCodeFile = true },
                                    onNewFolder = { showNewFolder = true },
                                    onImport = { importLauncher.launch(arrayOf("*/*")) },
                                    onImportFolder = { importFolderLauncher.launch(null) }
                                )
                                AppTab.FILES -> FilesTabContent(
                                    vm = vm,
                                    items = items,
                                    stateSource = state.source,
                                    currentPath = state.currentDirPath,
                                    selectedCategory = state.selectedCategory,
                                    isGrid = state.isGridView,
                                    isLoading = state.isLoading,
                                    selectedPaths = state.selectedPaths,
                                    hasAllFilesAccess = vm.hasAllFilesAccess(),
                                    onGrantStorage = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                            context.startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}")))
                                        }
                                    },
                                    onOpenSort = { showSortSheet = true },
                                    onItemClick = { item ->
                                        if (state.selectedPaths.isNotEmpty()) {
                                            vm.toggleSelection(item.path)
                                        } else if (item.isDirectory) {
                                            vm.navigateToDir(item.toFile())
                                        } else {
                                            vm.openFile(item)
                                        }
                                    },
                                    onItemLongClick = { vm.toggleSelection(it.path) },
                                    onMoreClick = { actionItem = it },
                                    onNewFile = { showNewCodeFile = true },
                                    onNewFolder = { showNewFolder = true },
                                    onImportFolder = { importFolderLauncher.launch(null) },
                                    onEmptyImport = { importLauncher.launch(arrayOf("*/*")) }
                                )
                                AppTab.STARRED -> {
                                    if (starred.isEmpty()) {
                                        EmptyStateView(R.drawable.ic_illus_empty_folder, "No starred files yet", "Star important files or folders for quick offline access.")
                                    } else {
                                        LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(starred, key = { it.path }) { st ->
                                                val file = File(st.path)
                                                val item = vm.storage.fileToDriveItem(file, runCatching { StorageSource.valueOf(st.source) }.getOrDefault(StorageSource.VAULT), setOf(st.path))
                                                DriveItemRow(
                                                    item = item,
                                                    selected = false,
                                                    selectionMode = false,
                                                    onClick = { if (file.isDirectory) vm.navigateToDir(file) else vm.openFileDirect(file) },
                                                    onLongClick = { actionItem = item },
                                                    onMoreClick = { actionItem = item }
                                                )
                                            }
                                        }
                                    }
                                }
                                AppTab.TRASH -> {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        if (trash.isNotEmpty()) {
                                            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                Text("${trash.size} item(s) in Trash", style = MaterialTheme.typography.bodyMedium)
                                                TextButton(onClick = { vm.emptyTrash() }) { Text("Empty Trash", color = DriveRed) }
                                            }
                                        }
                                        if (trash.isEmpty()) {
                                            EmptyStateView(R.drawable.ic_illus_empty_folder, "Trash is empty", "Deleted files stay here so you can restore them anytime.")
                                        } else {
                                            LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                items(trash, key = { it.trashPath }) { rec ->
                                                    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                                        Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                                            SvgIcon(if (rec.isDirectory) R.drawable.ic_folder else R.drawable.ic_file, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                                            Spacer(Modifier.width(12.dp))
                                                            Column(modifier = Modifier.weight(1f)) {
                                                                Text(rec.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                                Text(FormatUtils.formatSize(rec.sizeBytes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                            }
                                                            IconButton(onClick = { vm.restoreTrash(rec) }) { SvgIcon(R.drawable.ic_restore, tint = DriveGreen) }
                                                            IconButton(onClick = { vm.deleteTrashForever(rec) }) { SvgIcon(R.drawable.ic_trash, tint = DriveRed) }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialogs & Sheets
    actionItem?.let { item ->
        FileActionBottomSheet(
            item = item,
            onDismiss = { actionItem = null },
            onOpen = { if (item.isDirectory) vm.navigateToDir(item.toFile()) else vm.openFile(item) },
            onShare = { FormatUtils.shareFile(context, item.toFile()) },
            onToggleStar = { vm.toggleStar(item) },
            onRename = { renameItem = item },
            onMove = { vm.stageMoveOrCopy(listOf(item.path), isCopy = false) },
            onCopy = { vm.stageMoveOrCopy(listOf(item.path), isCopy = true) },
            onDuplicate = { vm.duplicateItem(item) },
            onTags = { vm.loadTagsFor(item.path); tagItem = item },
            onCompress = { showCompressDialog = listOf(item.toFile()) },
            onExtractHere = { vm.extractArchive(item.toFile(), item.toFile().parentFile ?: vm.storage.vaultRoot) },
            onExtractToNewFolder = {
                val out = File(item.toFile().parentFile ?: vm.storage.vaultRoot, item.toFile().nameWithoutExtension)
                vm.extractArchive(item.toFile(), out)
            },
            onRunLocalhost = { vm.runOnLocalhost(item.toFile()) },
            onWifiShare = {
                val dir = if (item.isDirectory) item.toFile() else (item.toFile().parentFile ?: vm.storage.vaultRoot)
                vm.toggleWifiServer(dir)
                vm.openDrawerSection(DrawerSection.WIFI_TRANSFER)
            },
            onOpenExternal = { FormatUtils.openExternal(context, item.toFile()) },
            onEncrypt = { vm.encryptItem(item) },
            onDetails = { detailsItem = item },
            onTrash = { vm.moveToTrash(item) }
        )
    }

    if (showNewFolder) {
        TextInputDialog("New Folder", "Folder name", onDismiss = { showNewFolder = false }) {
            vm.createFolder(it)
            showNewFolder = false
        }
    }
    if (showNewCodeFile) {
        NewCodeFileDialog(onDismiss = { showNewCodeFile = false }) { name, content ->
            vm.createFile(name, content, openAfter = true)
            showNewCodeFile = false
        }
    }
    renameItem?.let { item ->
        TextInputDialog("Rename", "New name", initialValue = item.name, confirmLabel = "Rename", onDismiss = { renameItem = null }) {
            vm.renameItem(item, it)
            renameItem = null
        }
    }
    detailsItem?.let { item ->
        DetailsDialog(item, detailsSha) { detailsItem = null }
    }
    tagItem?.let { item ->
        TagDialog(
            tags = tags,
            activeTags = state.activeFileTags,
            onToggle = { tag -> vm.toggleTag(item.path, tag) },
            onDismiss = { tagItem = null }
        )
    }
    showCompressDialog?.let { files ->
        TextInputDialog("Compress to ZIP", "Archive name", initialValue = "archive.zip", confirmLabel = "Create ZIP", onDismiss = { showCompressDialog = null }) { name ->
            vm.compressToZip(files, name)
            showCompressDialog = null
        }
    }

    if (state.progress.active) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { },
            title = { Text(state.progress.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinearProgressIndicator(
                        progress = { state.progress.progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "${(state.progress.progress * 100).toInt()}% · ${state.progress.detail}",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.cancelArchiveJob() }) { Text("Cancel") }
            }
        )
    }


    state.lastExtractedDirPath?.let { outPath ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { vm.clearLastExtractedDir() },
            title = { Text("Extraction Complete") },
            text = { Text("Files extracted to:\n${File(outPath).name}") },
            confirmButton = {
                TextButton(onClick = { vm.openLastExtractedFolder() }) { Text("Open Folder") }
            },
            dismissButton = {
                TextButton(onClick = { vm.clearLastExtractedDir() }) { Text("Close") }
            }
        )
    }

    if (showSortSheet) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showSortSheet = false },
            title = { Text("Sort By") },
            text = {
                Column {
                    SortField.entries.forEach { sf ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { vm.setSort(sf); showSortSheet = false }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (state.sortField == sf) {
                                SvgIcon(R.drawable.ic_check, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(sf.label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSortSheet = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun FabMiniRow(label: String, iconRes: Int, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
            Text(label, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.bodySmall)
        }
        SmallFloatingActionButton(onClick = onClick, containerColor = MaterialTheme.colorScheme.secondaryContainer) {
            SvgIcon(iconRes, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun HomeTabContent(
    stats: com.localdrive.app.data.model.StorageStats,
    recent: List<com.localdrive.app.data.db.RecentActivityEntity>,
    onQuickCategory: (FileCategory) -> Unit,
    onOpenVault: () -> Unit,
    onOpenDevice: () -> Unit,
    onOpenRecent: (com.localdrive.app.data.db.RecentActivityEntity) -> Unit,
    onNewHtml: () -> Unit,
    onNewFolder: () -> Unit,
    onImport: () -> Unit,
    onImportFolder: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SvgIcon(R.drawable.ic_storage, tint = DriveBlue, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Offline Vault Storage", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(FormatUtils.formatSize(stats.vaultUsedBytes), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("${stats.vaultFileCount} files · ${stats.vaultFolderCount} folders · ${FormatUtils.formatSize(stats.deviceFreeBytes)} free on device", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    val ratio = if (stats.deviceTotalBytes > 0) ((stats.deviceTotalBytes - stats.deviceFreeBytes).toFloat() / stats.deviceTotalBytes.toFloat()).coerceIn(0f, 1f) else 0f
                    LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)))
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = onOpenVault, modifier = Modifier.weight(1f)) { Text("Open Vault") }
                        OutlinedButton(onClick = onOpenDevice, modifier = Modifier.weight(1f)) { Text("Device Files") }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionCard("New File", R.drawable.ic_code, DriveGreen, Modifier.weight(1f), onNewHtml)
                    QuickActionCard("New Folder", R.drawable.ic_folder_filled, DriveBlue, Modifier.weight(1f), onNewFolder)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionCard("Import Files", R.drawable.ic_upload, DriveOrange, Modifier.weight(1f), onImport)
                    QuickActionCard("Import Folder", R.drawable.ic_folder, DriveBlue, Modifier.weight(1f), onImportFolder)
                }
            }
        }

        item {
            Text("Categories", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Triple(FileCategory.IMAGES, "Images", R.drawable.ic_image),
                    Triple(FileCategory.VIDEOS, "Videos", R.drawable.ic_video),
                    Triple(FileCategory.AUDIO, "Audio", R.drawable.ic_audio),
                    Triple(FileCategory.DOCUMENTS, "Docs", R.drawable.ic_pdf),
                    Triple(FileCategory.CODE, "Code", R.drawable.ic_code),
                    Triple(FileCategory.ARCHIVES, "Archives", R.drawable.ic_archive)
                ).forEach { (cat, label, icon) ->
                    FilterChip(
                        selected = false,
                        onClick = { onQuickCategory(cat) },
                        leadingIcon = { SvgIcon(icon, modifier = Modifier.size(16.dp)) },
                        label = { Text(label) }
                    )
                }
            }
        }

        item { Text("Recent Activity", style = MaterialTheme.typography.titleMedium) }
        if (recent.isEmpty()) {
            item {
                EmptyStateView(
                    illustrationRes = R.drawable.ic_illus_empty_folder,
                    title = "No recent files",
                    subtitle = "Files you open or edit in LocalDrive will appear here.",
                    ctaLabel = "Import First File",
                    onCtaClick = onImport
                )
            }
        } else {
            items(recent, key = { it.path }) { rec ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable { onOpenRecent(rec) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SvgIcon(if (rec.isDirectory) R.drawable.ic_folder_filled else R.drawable.ic_file, tint = DriveBlue)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rec.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(FormatUtils.formatDate(rec.openedAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionCard(title: String, icon: Int, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    Card(
        modifier = modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            SvgIcon(icon, tint = tint, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
}

@Composable
private fun FilesTabContent(
    vm: MainViewModel,
    items: List<DriveItem>,
    stateSource: StorageSource,
    currentPath: String,
    selectedCategory: FileCategory,
    isGrid: Boolean,
    isLoading: Boolean,
    selectedPaths: Set<String>,
    hasAllFilesAccess: Boolean,
    onGrantStorage: () -> Unit,
    onOpenSort: () -> Unit,
    onItemClick: (DriveItem) -> Unit,
    onItemLongClick: (DriveItem) -> Unit,
    onMoreClick: (DriveItem) -> Unit,
    onNewFile: () -> Unit,
    onNewFolder: () -> Unit,
    onImportFolder: () -> Unit,
    onEmptyImport: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Source switcher + sort row
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(selected = stateSource == StorageSource.VAULT, onClick = { vm.switchSource(StorageSource.VAULT) }, label = { Text("Vault") })
            FilterChip(selected = stateSource == StorageSource.DEVICE, onClick = { vm.switchSource(StorageSource.DEVICE) }, label = { Text("Device") })
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onOpenSort, modifier = Modifier.size(40.dp)) { SvgIcon(R.drawable.ic_sort, modifier = Modifier.size(20.dp)) }
        }

        // Prominent quick create & import bar (mobile-safe scrollable row)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onNewFile,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(36.dp)
            ) {
                SvgIcon(R.drawable.ic_add, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("New File", style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
            OutlinedButton(
                onClick = onNewFolder,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(36.dp)
            ) {
                SvgIcon(R.drawable.ic_folder, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("New Folder", style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
            OutlinedButton(
                onClick = onEmptyImport,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(36.dp)
            ) {
                SvgIcon(R.drawable.ic_upload, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Import", style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
            OutlinedButton(
                onClick = onImportFolder,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(36.dp)
            ) {
                SvgIcon(R.drawable.ic_folder_filled, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Folder", style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }

        // Device permission banner
        if (stateSource == StorageSource.DEVICE && !hasAllFilesAccess) {
            Surface(color = DriveYellow.copy(alpha = 0.2f), modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), shape = RoundedCornerShape(12.dp)) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Grant All Files Access to browse /sdcard", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Button(onClick = onGrantStorage) { Text("Allow") }
                }
            }
        }

        // Current path bar
        val displayRoot = if (stateSource == StorageSource.VAULT) vm.storage.vaultRoot.absolutePath else vm.storage.deviceRoot.absolutePath
        val relPath = currentPath.removePrefix(displayRoot).ifEmpty { "/" }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (stateSource == StorageSource.VAULT) "My Vault" else "Internal Storage",
                style = MaterialTheme.typography.bodySmall,
                color = DriveBlue,
                modifier = Modifier.clickable { vm.switchSource(stateSource) }
            )
            if (relPath != "/") {
                relPath.trim('/').split('/').forEach { seg ->
                    SvgIcon(R.drawable.ic_chevron_right, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(seg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Category chips
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FileCategory.entries.forEach { cat ->
                FilterChip(selected = selectedCategory == cat, onClick = { vm.setCategory(cat) }, label = { Text(cat.label) })
            }
        }

        when {
            isLoading -> if (isGrid) FileGridShimmer() else FileListShimmer()
            items.isEmpty() -> EmptyStateView(
                illustrationRes = R.drawable.ic_illus_empty_folder,
                title = "This folder is empty",
                subtitle = "Import files from your device or tap + to create folders and HTML/code files.",
                ctaLabel = "Import Files",
                onCtaClick = onEmptyImport
            )
            isGrid -> LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(items, key = { it.path }) { item ->
                    DriveItemCard(
                        item = item,
                        selected = item.path in selectedPaths,
                        onClick = { onItemClick(item) },
                        onLongClick = { onItemLongClick(item) },
                        onMoreClick = { onMoreClick(item) }
                    )
                }
            }
            else -> LazyColumn(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                items(items, key = { it.path }) { item ->
                    DriveItemRow(
                        item = item,
                        selected = item.path in selectedPaths,
                        selectionMode = selectedPaths.isNotEmpty(),
                        onClick = { onItemClick(item) },
                        onLongClick = { onItemLongClick(item) },
                        onMoreClick = { onMoreClick(item) }
                    )
                }
            }
        }
    }
}


@Composable
private fun MtDrawerSectionHeader(title: String, expanded: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        Icon(
            if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun MtDrawerStorageRow(
    icon: ImageVector,
    title: String,
    usedBytes: Long,
    availBytes: Long,
    fraction: Float,
    onClick: () -> Unit
) {
    val pct = (fraction * 100f).toInt().coerceIn(0, 100)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Color(0xFF212121)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                LinearProgressIndicator(
                    progress = { fraction.coerceIn(0f, 1f) },
                    modifier = Modifier.weight(1f).height(3.dp),
                    color = Color(0xFF4A9EFF),
                    trackColor = MaterialTheme.colorScheme.outlineVariant
                )
                Spacer(Modifier.width(6.dp))
                Text("$pct%", fontSize = 10.5.sp, color = Color(0xFF4A9EFF))
            }
            Spacer(Modifier.height(2.dp))
            Text(
                "${FormatUtils.formatSize(usedBytes)} used, ${FormatUtils.formatSize(availBytes)} available",
                fontSize = 10.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MtDrawerToolRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Color(0xFF212121)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(label, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}
