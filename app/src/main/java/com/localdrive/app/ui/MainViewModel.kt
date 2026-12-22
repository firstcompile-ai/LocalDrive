package com.localdrive.app.ui

import android.app.Application
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.localdrive.app.LocalDriveApp
import com.localdrive.app.data.crypto.VaultCryptoManager
import com.localdrive.app.data.db.RecentActivityEntity
import com.localdrive.app.data.db.StarredItemEntity
import com.localdrive.app.data.db.TagEntity
import com.localdrive.app.data.db.TrashRecordEntity
import com.localdrive.app.data.fs.ArchiveManager
import com.localdrive.app.data.fs.DuplicateScanner
import com.localdrive.app.data.model.AppTab
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.localdrive.app.data.model.ArchiveEntryInfo
import com.localdrive.app.data.model.ConflictPolicy
import com.localdrive.app.data.worker.ExtractArchiveWorker
import com.localdrive.app.data.model.DriveItem
import com.localdrive.app.data.model.DuplicateGroup
import com.localdrive.app.data.model.FileCategory
import com.localdrive.app.data.model.ServerState
import com.localdrive.app.data.model.SortField
import com.localdrive.app.data.model.StorageSource
import com.localdrive.app.data.model.StorageStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class DrawerSection { NONE, MT_DUAL_PANE, APK_EXTRACTOR, GREP_SEARCH, SHELL_RUNNER, DEV_UTILS, ENCRYPTED_VAULT, DUPLICATES, WIFI_TRANSFER, SETTINGS }

data class ProgressState(
    val active: Boolean = false,
    val title: String = "",
    val detail: String = "",
    val progress: Float = 0f
)

data class DriveUiState(
    val showOnboarding: Boolean = false,
    val isLocked: Boolean = false,
    val activeTab: AppTab = AppTab.HOME,
    val activeDrawerSection: DrawerSection = DrawerSection.MT_DUAL_PANE,
    val source: StorageSource = StorageSource.VAULT,
    val currentDirPath: String = "",
    val items: List<DriveItem> = emptyList(),
    val encryptedItems: List<DriveItem> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: FileCategory = FileCategory.ALL,
    val sortField: SortField = SortField.DATE_DESC,
    val isGridView: Boolean = true,
    val isLoading: Boolean = true,
    val selectedPaths: Set<String> = emptySet(),
    val storageStats: StorageStats = StorageStats(),
    val duplicateGroups: List<DuplicateGroup> = emptyList(),
    val isScanningDuplicates: Boolean = false,
    val duplicateScanFile: String = "",
    val themeMode: String = "DARK",
    val dynamicColor: Boolean = false,
    val showHidden: Boolean = false,
    val appLockEnabled: Boolean = false,
    val biometricEnabled: Boolean = false,
    val hasPin: Boolean = false,
    val snackbarMessage: String? = null,
    val progress: ProgressState = ProgressState(),
    val previewFile: File? = null,
    val localhostUrl: String? = null,
    val localhostTitle: String = "",
    val activeFileTags: List<String> = emptyList(),
    val moveClipboardPaths: List<String> = emptyList(),
    val isCopyClipboard: Boolean = false,
    val lastExtractedDirPath: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as LocalDriveApp
    val prefs = app.prefs
    val storage = app.storageManager
    val repo = app.repository
    val server = app.httpServer

    private val _ui = MutableStateFlow(
        DriveUiState(
            showOnboarding = !prefs.onboardingDone,
            isLocked = prefs.appLockEnabled && prefs.hasPin(),
            currentDirPath = storage.vaultRoot.absolutePath,
            isGridView = prefs.isGridView,
            sortField = runCatching { SortField.valueOf(prefs.sortFieldName) }.getOrDefault(SortField.DATE_DESC),
            themeMode = prefs.themeMode,
            dynamicColor = prefs.dynamicColorEnabled,
            showHidden = prefs.showHiddenFiles,
            appLockEnabled = prefs.appLockEnabled,
            biometricEnabled = prefs.biometricEnabled,
            hasPin = prefs.hasPin()
        )
    )
    val ui: StateFlow<DriveUiState> = _ui

    val starredItems: StateFlow<List<StarredItemEntity>> =
        repo.starredItems.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trashItems: StateFlow<List<TrashRecordEntity>> =
        repo.trashItems.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentItems: StateFlow<List<RecentActivityEntity>> =
        repo.recentItems.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tags: StateFlow<List<TagEntity>> =
        repo.tags.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val serverState: StateFlow<ServerState> = server.state

    private var archiveJob: Job? = null
    @Volatile private var cancelArchiveFlag = false

    val filteredItems: StateFlow<List<DriveItem>> = combine(_ui) { arr ->
        val state = arr[0]
        var list = state.items
        if (state.selectedCategory != FileCategory.ALL) {
            list = list.filter { it.isDirectory || it.category == state.selectedCategory }
        }
        val q = state.searchQuery.trim().lowercase()
        if (q.isNotEmpty()) {
            list = list.filter {
                it.name.lowercase().contains(q) ||
                    it.extension.lowercase().contains(q) ||
                    it.tags.any { t -> t.lowercase().contains(q) }
            }
        }
        val sorted = when (state.sortField) {
            SortField.NAME_ASC -> list.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
            SortField.NAME_DESC -> list.sortedWith(compareBy<DriveItem> { !it.isDirectory }.thenByDescending { it.name.lowercase() })
            SortField.DATE_DESC -> list.sortedWith(compareBy<DriveItem> { !it.isDirectory }.thenByDescending { it.lastModified })
            SortField.DATE_ASC -> list.sortedWith(compareBy({ !it.isDirectory }, { it.lastModified }))
            SortField.SIZE_DESC -> list.sortedWith(compareBy<DriveItem> { !it.isDirectory }.thenByDescending { it.sizeBytes })
            SortField.SIZE_ASC -> list.sortedWith(compareBy({ !it.isDirectory }, { it.sizeBytes }))
            SortField.TYPE -> list.sortedWith(compareBy({ !it.isDirectory }, { it.extension.lowercase() }, { it.name.lowercase() }))
        }
        sorted
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            repo.ensureDefaultTags()
            refreshAll()
        }
    }

    fun hasAllFilesAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }
    }

    fun completeOnboarding() {
        prefs.onboardingDone = true
        _ui.value = _ui.value.copy(showOnboarding = false)
        refreshAll()
    }

    fun unlockApp() {
        _ui.value = _ui.value.copy(isLocked = false)
    }

    fun setTab(tab: AppTab) {
        _ui.value = _ui.value.copy(activeTab = tab, activeDrawerSection = DrawerSection.NONE, selectedPaths = emptySet())
        if (tab == AppTab.HOME || tab == AppTab.FILES) refreshCurrentDir()
    }

    fun openDrawerSection(section: DrawerSection) {
        _ui.value = _ui.value.copy(activeDrawerSection = section, selectedPaths = emptySet())
        if (section == DrawerSection.ENCRYPTED_VAULT) refreshEncryptedVault()
    }

    fun closeDrawerSection() {
        _ui.value = _ui.value.copy(activeDrawerSection = DrawerSection.NONE)
    }

    fun switchSource(source: StorageSource) {
        val root = if (source == StorageSource.VAULT) storage.vaultRoot else storage.deviceRoot
        _ui.value = _ui.value.copy(
            source = source,
            currentDirPath = root.absolutePath,
            selectedPaths = emptySet(),
            activeTab = AppTab.FILES,
            activeDrawerSection = DrawerSection.NONE
        )
        refreshCurrentDir()
    }

    fun navigateToDir(dir: File) {
        if (!dir.exists() || !dir.isDirectory) return
        val newSource = if (dir.absolutePath.startsWith(storage.vaultRoot.absolutePath)) StorageSource.VAULT else StorageSource.DEVICE
        _ui.value = _ui.value.copy(
            currentDirPath = dir.absolutePath,
            source = newSource,
            selectedPaths = emptySet(),
            activeTab = AppTab.FILES,
            activeDrawerSection = DrawerSection.NONE
        )
        refreshCurrentDir()
    }

    fun navigateUp(): Boolean {
        val current = File(_ui.value.currentDirPath)
        val root = if (_ui.value.source == StorageSource.VAULT) storage.vaultRoot else storage.deviceRoot
        if (current.canonicalPath == root.canonicalPath) return false
        val parent = current.parentFile ?: return false
        navigateToDir(parent)
        return true
    }

    fun setSearch(query: String) {
        _ui.value = _ui.value.copy(searchQuery = query)
    }

    fun setCategory(category: FileCategory) {
        _ui.value = _ui.value.copy(selectedCategory = category)
    }

    fun setSort(field: SortField) {
        prefs.sortFieldName = field.name
        _ui.value = _ui.value.copy(sortField = field)
    }

    fun toggleGridView() {
        val next = !_ui.value.isGridView
        prefs.isGridView = next
        _ui.value = _ui.value.copy(isGridView = next)
    }

    fun toggleSelection(path: String) {
        val current = _ui.value.selectedPaths.toMutableSet()
        if (!current.add(path)) current.remove(path)
        _ui.value = _ui.value.copy(selectedPaths = current)
    }

    fun selectAllVisible() {
        val all = filteredItems.value.map { it.path }.toSet()
        _ui.value = _ui.value.copy(selectedPaths = all)
    }

    fun clearSelection() {
        _ui.value = _ui.value.copy(selectedPaths = emptySet())
    }

    fun refreshAll() {
        refreshCurrentDir()
        refreshStats()
        refreshEncryptedVault()
    }

    fun refreshCurrentDir() {
        viewModelScope.launch {
            _ui.value = _ui.value.copy(isLoading = true)
            val dir = File(_ui.value.currentDirPath)
            val list = repo.listDirectory(dir, _ui.value.source, _ui.value.showHidden)
            _ui.value = _ui.value.copy(items = list, isLoading = false)
        }
    }

    fun refreshStats() {
        viewModelScope.launch(Dispatchers.IO) {
            val stats = storage.computeVaultStats()
            _ui.value = _ui.value.copy(storageStats = stats)
        }
    }

    fun refreshEncryptedVault() {
        viewModelScope.launch(Dispatchers.IO) {
            val enc = storage.encryptedRoot.listFiles()
                ?.filter { it.isFile && it.name.endsWith(".ldvault") }
                ?.map { f ->
                    storage.fileToDriveItem(f, StorageSource.VAULT, isEncrypted = true)
                        .copy(name = VaultCryptoManager.displayNameOf(f))
                }
                ?.sortedByDescending { it.lastModified }
                .orEmpty()
            _ui.value = _ui.value.copy(encryptedItems = enc)
        }
    }

    fun showMessage(msg: String) {
        _ui.value = _ui.value.copy(snackbarMessage = msg)
    }

    fun clearMessage() {
        _ui.value = _ui.value.copy(snackbarMessage = null)
    }

    fun openFile(item: DriveItem) {
        viewModelScope.launch {
            repo.recordRecent(item)
            _ui.value = _ui.value.copy(previewFile = item.toFile())
        }
    }

    fun openFileDirect(file: File) {
        if (!file.exists()) {
            showMessage("File not found")
            return
        }
        _ui.value = _ui.value.copy(previewFile = file)
    }

    fun closePreview() {
        _ui.value = _ui.value.copy(previewFile = null)
        refreshAll()
    }

    fun createFolder(name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = storage.createFolder(File(_ui.value.currentDirPath), name)
            res.onSuccess {
                showMessage("Folder created: ${it.name}")
                refreshAll()
            }.onFailure {
                showMessage(it.message ?: "Failed to create folder")
            }
        }
    }

    fun createFile(name: String, content: String, openAfter: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = storage.createFile(File(_ui.value.currentDirPath), name, content)
            res.onSuccess { file ->
                showMessage("Created: ${file.name}")
                refreshAll()
                if (openAfter) {
                    _ui.value = _ui.value.copy(previewFile = file)
                }
            }.onFailure {
                showMessage(it.message ?: "Failed to create file")
            }
        }
    }

    fun importUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val dest = File(_ui.value.currentDirPath)
            var count = 0
            uris.forEach { uri ->
                if (storage.importFromUri(uri, dest).isSuccess) count++
            }
            showMessage("Imported $count file(s)")
            refreshAll()
        }
    }

    fun renameItem(item: DriveItem, newName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            storage.rename(item.toFile(), newName)
                .onSuccess { updated ->
                    repo.syncPathUpdate(item.path, updated)
                    showMessage("Renamed to ${updated.name}")
                    refreshAll()
                }
                .onFailure { showMessage(it.message ?: "Rename failed") }
        }
    }

    fun duplicateItem(item: DriveItem) {
        viewModelScope.launch(Dispatchers.IO) {
            storage.duplicateItem(item.toFile())
                .onSuccess {
                    showMessage("Duplicated: ${it.name}")
                    refreshAll()
                }
                .onFailure { showMessage(it.message ?: "Duplicate failed") }
        }
    }

    fun toggleStar(item: DriveItem) {
        viewModelScope.launch {
            val nowStarred = repo.toggleStar(item)
            showMessage(if (nowStarred) "Added to Starred" else "Removed from Starred")
            refreshCurrentDir()
        }
    }

    fun loadTagsFor(path: String) {
        viewModelScope.launch {
            _ui.value = _ui.value.copy(activeFileTags = repo.getTagsForPath(path))
        }
    }

    fun toggleTag(path: String, tagName: String) {
        viewModelScope.launch {
            repo.toggleTag(path, tagName)
            _ui.value = _ui.value.copy(activeFileTags = repo.getTagsForPath(path))
            refreshCurrentDir()
        }
    }

    fun moveToTrash(item: DriveItem) {
        viewModelScope.launch {
            repo.moveToTrash(item)
                .onSuccess {
                    showMessage("Moved to Trash")
                    refreshAll()
                }
                .onFailure { showMessage(it.message ?: "Could not delete") }
        }
    }

    fun moveSelectedToTrash() {
        val paths = _ui.value.selectedPaths.toList()
        val itemsToDelete = _ui.value.items.filter { it.path in paths }
        clearSelection()
        viewModelScope.launch {
            var count = 0
            itemsToDelete.forEach { if (repo.moveToTrash(it).isSuccess) count++ }
            showMessage("Moved $count item(s) to Trash")
            refreshAll()
        }
    }

    fun restoreTrash(record: TrashRecordEntity) {
        viewModelScope.launch {
            repo.restoreTrash(record)
                .onSuccess {
                    showMessage("Restored: ${record.displayName}")
                    refreshAll()
                }
                .onFailure { showMessage(it.message ?: "Restore failed") }
        }
    }

    fun deleteTrashForever(record: TrashRecordEntity) {
        viewModelScope.launch {
            repo.deleteTrashForever(record)
            showMessage("Deleted forever")
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            repo.emptyTrash()
            showMessage("Trash emptied")
        }
    }

    fun stageMoveOrCopy(paths: List<String>, isCopy: Boolean) {
        _ui.value = _ui.value.copy(
            moveClipboardPaths = paths,
            isCopyClipboard = isCopy,
            selectedPaths = emptySet()
        )
        showMessage(if (isCopy) "Navigate to destination and tap Paste Copy" else "Navigate to destination and tap Paste Move")
    }

    fun clearClipboard() {
        _ui.value = _ui.value.copy(moveClipboardPaths = emptyList())
    }

    fun pasteClipboardHere() {
        val paths = _ui.value.moveClipboardPaths
        val isCopy = _ui.value.isCopyClipboard
        val destDir = File(_ui.value.currentDirPath)
        clearClipboard()
        viewModelScope.launch(Dispatchers.IO) {
            var count = 0
            paths.forEach { p ->
                val f = File(p)
                if (f.exists()) {
                    val res = if (isCopy) storage.copyItem(f, destDir) else storage.moveItem(f, destDir)
                    if (res.isSuccess) count++
                }
            }
            showMessage(if (isCopy) "Copied $count item(s)" else "Moved $count item(s)")
            refreshAll()
        }
    }

    fun encryptItem(item: DriveItem) {
        if (item.isDirectory) {
            showMessage("Encrypt individual files inside the folder")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            VaultCryptoManager.encryptToVault(item.toFile(), storage.encryptedRoot)
                .onSuccess {
                    showMessage("Locked in Encrypted Vault")
                    refreshAll()
                }
                .onFailure { showMessage(it.message ?: "Encryption failed") }
        }
    }

    fun decryptVaultItem(item: DriveItem) {
        viewModelScope.launch(Dispatchers.IO) {
            VaultCryptoManager.decryptFromVault(item.toFile(), storage.vaultRoot)
                .onSuccess { out ->
                    item.toFile().delete()
                    showMessage("Decrypted to Vault: ${out.name}")
                    refreshAll()
                }
                .onFailure { showMessage(it.message ?: "Decryption failed") }
        }
    }

    fun cancelArchiveJob() {
        cancelArchiveFlag = true
        archiveJob?.cancel()
        _ui.value = _ui.value.copy(progress = ProgressState())
        showMessage("Operation cancelled")
    }

    fun importFolderTree(treeUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val dest = File(_ui.value.currentDirPath)
            _ui.value = _ui.value.copy(progress = ProgressState(true, "Importing folder", "Copying files...", 0.25f))
            val res = storage.importFolderTree(treeUri, dest)
            _ui.value = _ui.value.copy(progress = ProgressState())
            res.onSuccess { count ->
                showMessage("Imported $count file(s) from folder")
                refreshAll()
            }.onFailure {
                showMessage(it.message ?: "Folder import failed")
            }
        }
    }

    fun extractArchive(
        archive: File,
        destDir: File,
        selectedEntries: Set<String>? = null,
        conflictPolicy: ConflictPolicy = ConflictPolicy.AUTO_RENAME
    ) {
        val wm = WorkManager.getInstance(app)
        val req = OneTimeWorkRequestBuilder<ExtractArchiveWorker>()
            .setInputData(
                ExtractArchiveWorker.buildInput(
                    archivePath = archive.absolutePath,
                    destPath = destDir.absolutePath,
                    selectedEntries = selectedEntries,
                    conflictPolicy = conflictPolicy
                )
            )
            .build()
        _ui.value = _ui.value.copy(progress = ProgressState(true, "Extracting ${archive.name}", "Starting in background...", 0.05f))
        wm.enqueue(req)

        archiveJob?.cancel()
        archiveJob = viewModelScope.launch {
            wm.getWorkInfoByIdFlow(req.id).collect { info ->
                if (info == null) return@collect
                when (info.state) {
                    WorkInfo.State.RUNNING -> {
                        val p = info.progress.getFloat(ExtractArchiveWorker.KEY_PROGRESS, 0.1f)
                        val d = info.progress.getString(ExtractArchiveWorker.KEY_DETAIL) ?: "Extracting..."
                        _ui.value = _ui.value.copy(progress = ProgressState(true, "Extracting ${archive.name}", d, p))
                    }
                    WorkInfo.State.SUCCEEDED -> {
                        val count = info.outputData.getInt(ExtractArchiveWorker.KEY_COUNT, 0)
                        _ui.value = _ui.value.copy(
                            progress = ProgressState(),
                            lastExtractedDirPath = destDir.absolutePath
                        )
                        showMessage("Extracted $count file(s) to ${destDir.name}")
                        refreshAll()
                        return@collect
                    }
                    WorkInfo.State.FAILED -> {
                        val err = info.outputData.getString(ExtractArchiveWorker.KEY_ERROR) ?: "Extraction failed"
                        _ui.value = _ui.value.copy(progress = ProgressState())
                        showMessage(err)
                        return@collect
                    }
                    WorkInfo.State.CANCELLED -> {
                        _ui.value = _ui.value.copy(progress = ProgressState())
                        showMessage("Extraction cancelled")
                        return@collect
                    }
                    else -> Unit
                }
            }
        }
    }

    fun compressToZip(sources: List<File>, zipName: String) {
        cancelArchiveFlag = false
        archiveJob?.cancel()
        val destDir = File(_ui.value.currentDirPath)
        val outZip = storage.uniqueFile(destDir, if (zipName.endsWith(".zip")) zipName else "$zipName.zip")
        archiveJob = viewModelScope.launch(Dispatchers.IO) {
            _ui.value = _ui.value.copy(progress = ProgressState(true, "Compressing ${outZip.name}", "Starting...", 0.05f))
            val res = ArchiveManager.compressToZip(
                sources = sources,
                outputZip = outZip,
                onProgress = { pct, label ->
                    _ui.value = _ui.value.copy(progress = ProgressState(true, "Compressing ${outZip.name}", label, pct))
                },
                isCancelled = { cancelArchiveFlag }
            )
            _ui.value = _ui.value.copy(progress = ProgressState())
            clearSelection()
            res.onSuccess {
                showMessage("Created ${it.name}")
                refreshAll()
            }.onFailure {
                showMessage(it.message ?: "Compression failed")
            }
        }
    }

    fun runOnLocalhost(target: File) {
        val dir = if (target.isDirectory) target else (target.parentFile ?: storage.vaultRoot)
        val st = server.startLocalhost(dir)
        val url = if (target.isFile) "${st.url}/${target.name}" else st.url
        _ui.value = _ui.value.copy(localhostUrl = url, localhostTitle = target.name)
    }

    fun closeLocalhostPreview() {
        _ui.value = _ui.value.copy(localhostUrl = null)
    }

    fun toggleWifiServer(dir: File = File(_ui.value.currentDirPath)) {
        if (server.state.value.isRunning && server.state.value.isWifiMode) {
            server.stop()
            showMessage("Wi-Fi server stopped")
        } else {
            val st = server.startWifiTransfer(dir)
            showMessage("Wi-Fi server live at ${st.url}")
        }
    }

    fun scanDuplicates() {
        viewModelScope.launch(Dispatchers.IO) {
            _ui.value = _ui.value.copy(isScanningDuplicates = true, duplicateScanFile = "Starting...")
            val root = if (_ui.value.source == StorageSource.VAULT) storage.vaultRoot else storage.deviceRoot
            val groups = DuplicateScanner.scan(root, _ui.value.source, storage) { name ->
                _ui.value = _ui.value.copy(duplicateScanFile = name)
            }
            _ui.value = _ui.value.copy(
                isScanningDuplicates = false,
                duplicateScanFile = "",
                duplicateGroups = groups
            )
            showMessage("Found ${groups.size} duplicate group(s)")
        }
    }

    fun deleteDuplicateKeepFirst(group: DuplicateGroup) {
        viewModelScope.launch(Dispatchers.IO) {
            var removed = 0
            group.files.drop(1).forEach { item ->
                if (repo.moveToTrash(item).isSuccess) removed++
            }
            showMessage("Removed $removed duplicate(s)")
            scanDuplicates()
            refreshAll()
        }
    }

    fun setThemeMode(mode: String) {
        prefs.themeMode = mode
        _ui.value = _ui.value.copy(themeMode = mode)
    }

    fun setDynamicColor(enabled: Boolean) {
        prefs.dynamicColorEnabled = enabled
        _ui.value = _ui.value.copy(dynamicColor = enabled)
    }

    fun setShowHidden(enabled: Boolean) {
        prefs.showHiddenFiles = enabled
        _ui.value = _ui.value.copy(showHidden = enabled)
        refreshCurrentDir()
    }

    fun setupPin(pin: String) {
        prefs.setPin(pin)
        prefs.appLockEnabled = true
        _ui.value = _ui.value.copy(hasPin = true, appLockEnabled = true)
        showMessage("PIN lock enabled")
    }

    fun disableAppLock() {
        prefs.clearPin()
        prefs.biometricEnabled = false
        _ui.value = _ui.value.copy(hasPin = false, appLockEnabled = false, biometricEnabled = false)
        showMessage("App lock disabled")
    }

    fun setBiometricEnabled(enabled: Boolean) {
        prefs.biometricEnabled = enabled
        _ui.value = _ui.value.copy(biometricEnabled = enabled)
    }

    suspend fun computeSha256(file: File): String = withContext(Dispatchers.IO) {
        storage.computeSha256(file)
    }

    suspend fun listArchiveEntries(file: File): Result<List<ArchiveEntryInfo>> = withContext(Dispatchers.IO) {
        ArchiveManager.listEntries(file)
    }

    fun clearLastExtractedDir() {
        _ui.value = _ui.value.copy(lastExtractedDirPath = null)
    }

    fun openLastExtractedFolder() {
        val path = _ui.value.lastExtractedDirPath ?: return
        _ui.value = _ui.value.copy(lastExtractedDirPath = null, previewFile = null)
        navigateToDir(File(path))
    }

    fun importAndOpenExternalUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val dest = File(storage.vaultRoot, "ImportedArchives").apply { mkdirs() }
            storage.importFromUri(uri, dest)
                .onSuccess { file ->
                    refreshAll()
                    _ui.value = _ui.value.copy(previewFile = file)
                }
                .onFailure {
                    showMessage(it.message ?: "Unable to open shared archive")
                }
        }
    }
}
