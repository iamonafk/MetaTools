package com.example.ui.screens.filemanager

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.filemanager.FileManagerPermissionHelper
import com.example.data.filemanager.FileManagerStorageEngine
import com.example.model.FmCrossToolAction
import com.example.model.FmItem
import com.example.model.FmTab
import com.example.ui.icons.SolarBoldIcons
import com.example.ui.icons.SolarIcon
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.FileManagerViewModel

/**
 * Full-screen MetaTools Advanced File Manager overlay opened from the clickable
 * MetaTools header title menu. Uses the exact supplied ic_file_manager.xml icon
 * and preserves the existing MetaTools bottom navigation unchanged.
 */
@Composable
fun FileManagerRootOverlay(
    onClose: () -> Unit,
    onLaunchCrossTool: (FmCrossToolAction, FmItem) -> Unit = { _, _ -> },
    fileManagerViewModel: FileManagerViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val theme = LocalMetaTheme.current
    val state by fileManagerViewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        fileManagerViewModel.ensureInitialized()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    fileManagerViewModel.onPermissionsChanged()
                    fileManagerViewModel.startLiveObservers()
                }
                Lifecycle.Event.ON_PAUSE -> fileManagerViewModel.stopLiveObservers()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            fileManagerViewModel.stopLiveObservers()
        }
    }

    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        fileManagerViewModel.onPermissionsChanged()
    }

    val safTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) fileManagerViewModel.addSafTreeUri(uri)
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) fileManagerViewModel.importFileViaPicker(uri)
    }

    val grantAllFilesAccess: () -> Unit = {
        val opened = FileManagerPermissionHelper.openAllFilesAccessSettings(context)
        if (!opened) {
            Toast.makeText(context, "Open Android Settings → Apps → MetaTools → Permissions to grant storage access.", Toast.LENGTH_LONG).show()
        }
    }

    val requestMediaAccess: () -> Unit = {
        mediaPermissionLauncher.launch(FileManagerPermissionHelper.requiredRuntimeMediaPermissions())
    }

    fun shareItems(items: List<FmItem>) {
        if (items.isEmpty()) return
        val uris = ArrayList<Uri>()
        var commonMime = "*/*"
        items.forEach { item ->
            if (!item.isDirectory) {
                FileManagerStorageEngine.getShareableUri(context, item).onSuccess { uris.add(it) }
                if (items.size == 1) commonMime = item.mimeType
            }
        }
        if (uris.isEmpty()) {
            Toast.makeText(context, "Select one or more files to share.", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = commonMime
                putExtra(Intent.EXTRA_STREAM, uris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Share via Android")) }
            .onFailure { Toast.makeText(context, "No compatible app available to share.", Toast.LENGTH_SHORT).show() }
    }

    fun requestInstallApk(item: FmItem) {
        FileManagerStorageEngine.getShareableUri(context, item).onSuccess { uri ->
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
                .onFailure {
                    Toast.makeText(
                        context,
                        "Android requires user consent and a compatible package installer to open APK files.",
                        Toast.LENGTH_LONG
                    ).show()
                }
        }.onFailure {
            Toast.makeText(context, "Cannot prepare APK: ${it.message}", Toast.LENGTH_SHORT).show()
        }
    }

    BackHandler {
        if (state.isLocked || !fileManagerViewModel.navigateUp()) {
            onClose()
        }
    }

    val topPad = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val botPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Surface(
        modifier = Modifier.fillMaxSize().testTag("file_manager_root_overlay"),
        color = theme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = topPad, bottom = botPad)
        ) {
            // Top bar using exact supplied XML icon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(
                        onClick = {
                            if (state.isLocked || !fileManagerViewModel.navigateUp()) onClose()
                        },
                        modifier = Modifier.size(48.dp).testTag("fm_back_button")
                    ) {
                        SolarIcon(SolarBoldIcons.ArrowLeft, "Back", theme.textPrimary)
                    }
                    Icon(
                        painter = painterResource(id = R.drawable.ic_file_manager),
                        contentDescription = "File Manager",
                        tint = theme.accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "File Manager",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(17.5f),
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = { fileManagerViewModel.rebuildFullIndex() }, modifier = Modifier.size(48.dp).testTag("fm_header_refresh")) {
                    SolarIcon(SolarBoldIcons.Refresh, "Rescan storage", theme.accent, 20.dp)
                }
                IconButton(onClick = onClose, modifier = Modifier.size(48.dp).testTag("fm_close_button")) {
                    SolarIcon(SolarBoldIcons.Close, "Close File Manager", theme.textSecondary)
                }
            }
            HorizontalDivider(color = theme.border)

            if (state.isLocked) {
                var pinInput by remember { mutableStateOf("") }
                Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Lock, null, tint = theme.accent, modifier = Modifier.size(42.dp))
                        Text("File Manager Locked", color = theme.textPrimary, fontFamily = theme.fontHeading, fontSize = theme.scaledSp(18f), fontWeight = FontWeight.Bold)
                        Text("Enter your File Manager PIN to continue.", color = theme.textSecondary, fontSize = theme.scaledSp(12.5f))
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { pinInput = it },
                            label = { Text("PIN") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        state.errorMessage?.let { Text(it, color = theme.errorColor, fontSize = theme.scaledSp(12f)) }
                        Button(onClick = { fileManagerViewModel.unlockWithPin(pinInput) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Unlock")
                        }
                    }
                }
                return@Column
            }

            // Status / Error Banner
            if (state.statusMessage != null || state.errorMessage != null) {
                val isErr = state.errorMessage != null
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isErr) theme.errorColor.copy(alpha = 0.16f) else theme.accentContainer)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = state.errorMessage ?: state.statusMessage.orEmpty(),
                        color = if (isErr) theme.errorColor else theme.textPrimary,
                        fontSize = theme.scaledSp(12f),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { fileManagerViewModel.dismissMessages() }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close, "Dismiss message", tint = theme.textSecondary, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Inner Navigation Strip (does NOT alter MetaTools bottom nav!)
            if (state.inspectedFile == null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FmTab.entries.forEach { tab ->
                        val selected = state.activeTab == tab
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) theme.accentContainer else theme.cardContainerColor())
                                .border(1.dp, if (selected) theme.accent else theme.border, RoundedCornerShape(10.dp))
                                .clickable { fileManagerViewModel.selectTab(tab) }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("fm_tab_${tab.name.lowercase()}")
                        ) {
                            Text(
                                text = tab.label,
                                color = if (selected) theme.accent else theme.textSecondary,
                                fontSize = theme.scaledSp(12.5f),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Content Area
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.isInspecting -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = theme.accent)
                        }
                    }
                    state.inspectedFile != null -> {
                        FileInspectorScreen(
                            inspection = state.inspectedFile!!,
                            onBack = { fileManagerViewModel.closeInspector() },
                            onShare = { shareItems(listOf(it)) },
                            onCrossToolAction = onLaunchCrossTool,
                            onTransformImage = { item, rot, maxPx, fmt, ext, q ->
                                fileManagerViewModel.transformImage(item, rot, maxPx, fmt, ext, q)
                            },
                            onRequestInstallApk = ::requestInstallApk,
                            onInspectArchive = {
                                fileManagerViewModel.closeInspector()
                                fileManagerViewModel.inspectArchive(it)
                            }
                        )
                    }
                    state.activeTab == FmTab.DASHBOARD -> {
                        FileManagerDashboardView(
                            state = state,
                            onOpenVolume = { vol -> fileManagerViewModel.navigateToDirectory(vol.rootPath, vol.isSafTree, vol.label, resetBreadcrumbs = true) },
                            onRemoveSafVolume = { fileManagerViewModel.removeSafTreeUri(it) },
                            onGrantAllFilesAccess = grantAllFilesAccess,
                            onRequestMediaAccess = requestMediaAccess,
                            onGrantSafFolder = { safTreeLauncher.launch(null) },
                            onImportFile = { importFileLauncher.launch(arrayOf("*/*")) },
                            onOpenCategory = { fileManagerViewModel.openCategory(it) },
                            onOpenTab = { fileManagerViewModel.selectTab(it) },
                            onOpenTrash = { fileManagerViewModel.openTrash() },
                            onOpenPath = { path, isSaf, label -> fileManagerViewModel.navigateToDirectory(path, isSaf, label, resetBreadcrumbs = true) },
                            onInspectFile = { fileManagerViewModel.inspectItem(it) },
                            onLaunchCrossTool = onLaunchCrossTool,
                            onRefresh = { fileManagerViewModel.rebuildFullIndex() }
                        )
                    }
                    state.activeTab == FmTab.BROWSER -> {
                        FileManagerBrowserView(
                            state = state,
                            onNavigateBreadcrumb = { path, isSaf, label -> fileManagerViewModel.navigateToDirectory(path, isSaf, label) },
                            onOpenItem = { item -> fileManagerViewModel.navigateToDirectory(item.pathOrUri, item.isSafUri, item.name) },
                            onInspectItem = { fileManagerViewModel.inspectItem(it) },
                            onLaunchCrossTool = onLaunchCrossTool,
                            onSystemOpenWith = { fileManagerViewModel.openSystemAppChooser(it) },
                            onInspectArchive = { fileManagerViewModel.inspectArchive(it) },
                            onExtractArchive = { fileManagerViewModel.extractArchive(it) },
                            onVerifyArchive = { fileManagerViewModel.verifyArchive(it) },
                            onCalculateFolderSize = { fileManagerViewModel.calculateFolderSize(it) },
                            onCreateShortcut = { fileManagerViewModel.createFolderShortcut(it) },
                            onRestoreTrash = { fileManagerViewModel.restoreTrashItems(it) },
                            onToggleSelect = { fileManagerViewModel.toggleSelect(it) },
                            onSelectAll = { fileManagerViewModel.selectAll() },
                            onClearSelection = { fileManagerViewModel.clearSelection() },
                            onInvertSelection = { fileManagerViewModel.invertSelection() },
                            onCreateFolder = { fileManagerViewModel.createFolder(it) },
                            onCreateFile = { n, b -> fileManagerViewModel.createTextFile(n, b) },
                            onRename = { item, newName -> fileManagerViewModel.renameItem(item, newName) },
                            onDuplicate = { fileManagerViewModel.duplicateItems(it) },
                            onStageClipboard = { items, op -> fileManagerViewModel.stageClipboard(items, op) },
                            onPaste = { fileManagerViewModel.pasteClipboardHere() },
                            onClearClipboard = { fileManagerViewModel.clearClipboard() },
                            onDelete = { items, perm -> fileManagerViewModel.deleteItems(items, perm) },
                            onZip = { items, name -> fileManagerViewModel.createZipFromItems(items, name) },
                            onShare = ::shareItems,
                            onBatchRename = { items, rule -> fileManagerViewModel.applyBatchRename(items, rule) },
                            onUndo = { fileManagerViewModel.undoLastAction() },
                            onTogglePin = { fileManagerViewModel.togglePin(it) },
                            onToggleFavorite = { fileManagerViewModel.toggleFavorite(it) },
                            onSaveFolderMeta = { fileManagerViewModel.saveFolderMeta(it) },
                            onUpdateViewMode = { fileManagerViewModel.updateViewMode(it) },
                            onUpdateSort = { f, d -> fileManagerViewModel.updateSort(f, d) },
                            onRefresh = { fileManagerViewModel.refreshActiveFolderIncremental() },
                            onImportFile = { importFileLauncher.launch(arrayOf("*/*")) }
                        )
                    }
                    state.activeTab == FmTab.SEARCH -> {
                        FileManagerSearchView(
                            state = state,
                            onUpdateQuery = { fileManagerViewModel.updateSearchQuery(it) },
                            onSaveSearch = { fileManagerViewModel.saveCurrentSearch(it) },
                            onDeleteSavedSearch = { fileManagerViewModel.deleteSavedSearch(it) },
                            onInspectItem = { fileManagerViewModel.inspectItem(it) },
                            onOpenDirectory = { fileManagerViewModel.navigateToDirectory(it.pathOrUri, it.isSafUri, it.name) },
                            onLaunchCrossTool = onLaunchCrossTool,
                            onSystemOpenWith = { fileManagerViewModel.openSystemAppChooser(it) },
                            onShare = { shareItems(listOf(it)) }
                        )
                    }
                    state.activeTab == FmTab.ARCHIVES -> {
                        FileManagerArchiveView(
                            state = state,
                            onInspectArchive = { fileManagerViewModel.inspectArchive(it) },
                            onExtractArchive = { item, sel -> fileManagerViewModel.extractArchive(item, sel) },
                            onVerifyArchive = { fileManagerViewModel.verifyArchive(it) },
                            onBackFromArchive = { fileManagerViewModel.navigateUp() }
                        )
                    }
                    state.activeTab == FmTab.ANALYZER -> {
                        FileManagerAnalyzerView(
                            state = state,
                            onRunAnalysis = { fileManagerViewModel.runStorageAnalysis() },
                            onCancelAnalysis = { fileManagerViewModel.cancelAnalysis() },
                            onInspectItem = { fileManagerViewModel.inspectItem(it) },
                            onDeleteReviewed = { fileManagerViewModel.deleteItems(it, permanent = false) }
                        )
                    }
                    state.activeTab == FmTab.TASKS -> {
                        FileManagerTasksView(
                            state = state,
                            onClearHistory = { fileManagerViewModel.clearTaskHistory() }
                        )
                    }
                    state.activeTab == FmTab.SETTINGS -> {
                        FileManagerSettingsAndCapabilitiesView(
                            state = state,
                            onUpdatePrefs = { fileManagerViewModel.updatePrefs(it) },
                            onEnablePin = { fileManagerViewModel.enablePinLock(it) },
                            onDisablePin = { fileManagerViewModel.disablePinLock() },
                            onLockNow = { fileManagerViewModel.lockNow() },
                            onClearShareCache = { fileManagerViewModel.clearTempShareCache() },
                            onAddOrgRule = { fileManagerViewModel.addOrgRule(it) },
                            onDeleteOrgRule = { fileManagerViewModel.deleteOrgRule(it) },
                            onExecuteOrgPlan = { fileManagerViewModel.executeOrganizationPlan(it) }
                        )
                    }
                }
            }
        }
    }

    state.calculatedFolderResult?.let { (name, count, bytes) ->
        FmFolderSizeDialog(
            name = name,
            fileCount = count,
            totalBytes = bytes,
            onDismiss = { fileManagerViewModel.dismissCalculatedFolderResult() }
        )
    }
}
