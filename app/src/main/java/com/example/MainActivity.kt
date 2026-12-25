package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AppScreenTarget
import com.example.ui.components.MappingSourceDialog
import com.example.ui.components.MergeMappingDialog
import com.example.ui.components.StickyBottomNavBar
import com.example.ui.components.StickyTopHeader
import com.example.ui.components.theme.ThemedScreenBackground
import com.example.ui.screens.FlagsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PerformanceDiagnosticsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ToolsScreen
import com.example.data.direct.DirectNotificationManager
import com.example.ui.screens.devoptions.DevOptionsScreen
import com.example.ui.screens.direct.DirectRootOverlay
import com.example.ui.theme.LocalMetaTheme
import com.example.ui.theme.MetaToolsTheme
import com.example.viewmodel.AppTab
import com.example.viewmodel.DevOptionsViewModel
import com.example.viewmodel.DirectViewModel
import com.example.viewmodel.MetaToolsViewModel
import com.example.viewmodel.ThemeViewModel
import com.example.viewmodel.UiEvent
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: MetaToolsViewModel by viewModels()
    private val themeViewModel: ThemeViewModel by viewModels()
    private val devOptionsViewModel: DevOptionsViewModel by viewModels()
    private val directViewModel: DirectViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        com.example.data.perf.DisplayRefreshController.applyOptimalRefreshRate(this)
        com.example.data.theme.AppUiPresetController.ensureInitialized(this)
        com.example.data.direct.DirectFirebaseBootstrap.ensureInitialized(applicationContext)
        handleDirectDeepLink(intent)

        setContent {
            val activeTheme by themeViewModel.activeConfig.collectAsStateWithLifecycle()
            val deviceFonts by themeViewModel.deviceFonts.collectAsStateWithLifecycle()

            MetaToolsTheme(
                themeConfig = activeTheme,
                deviceFonts = deviceFonts
            ) {
                MainScreen(
                    viewModel = viewModel,
                    themeViewModel = themeViewModel,
                    devOptionsViewModel = devOptionsViewModel,
                    directViewModel = directViewModel
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDirectDeepLink(intent)
    }

    private fun handleDirectDeepLink(intent: Intent?) {
        val convId = intent?.getStringExtra(DirectNotificationManager.EXTRA_DIRECT_CONVERSATION_ID)
        if (!convId.isNullOrBlank()) {
            directViewModel.openDirect(convId)
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_UP &&
            event.keyCode == KeyEvent.KEYCODE_D &&
            event.isCtrlPressed &&
            event.isShiftPressed
        ) {
            if (devOptionsViewModel.isOpen.value) {
                devOptionsViewModel.closeDeveloperOptions()
            } else {
                devOptionsViewModel.openDeveloperOptions()
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}

@Composable
fun MainScreen(
    viewModel: MetaToolsViewModel,
    themeViewModel: ThemeViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
    devOptionsViewModel: DevOptionsViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
    directViewModel: DirectViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val resolvedTheme = LocalMetaTheme.current

    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val showSettingsSheet by viewModel.showSettingsSheet.collectAsStateWithLifecycle()
    val showDiagnosticsScreen by viewModel.showDiagnosticsScreen.collectAsStateWithLifecycle()
    val showSourceDialog by viewModel.showSourceDialog.collectAsStateWithLifecycle()
    val showMergeMappingDialog by viewModel.showMergeMappingDialog.collectAsStateWithLifecycle()
    val mappingSource by viewModel.mappingSource.collectAsStateWithLifecycle()
    val hasCustomMapping by viewModel.hasCustomMapping.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val isDevOptionsOpen by devOptionsViewModel.isOpen.collectAsStateWithLifecycle()
    val isDirectOpen by directViewModel.isOverlayOpen.collectAsStateWithLifecycle()
    val directUnreadCount by directViewModel.totalUnreadCount.collectAsStateWithLifecycle()

    var toolsSearchActive by remember { mutableStateOf(false) }
    var toolsSearchQuery by remember { mutableStateOf("") }
    var profileSearchActive by remember { mutableStateOf(false) }
    var profileSearchQuery by remember { mutableStateOf("") }

    // Clear unrelated inline search contexts when switching tabs
    LaunchedEffect(currentTab) {
        if (currentTab != AppTab.TOOLS) {
            toolsSearchActive = false
            toolsSearchQuery = ""
        }
        if (currentTab != AppTab.PROFILE) {
            profileSearchActive = false
            profileSearchQuery = ""
        }
    }

    // SAF File picker launcher for custom JSON mapping
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val displayName = queryDisplayName(context, uri) ?: "custom_mapping.json"
            viewModel.importCustomMapping(uri, displayName)
        }
    }

    // SAF File picker for comparison: Old Mapping
    val oldComparePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val displayName = queryDisplayName(context, uri) ?: "old_mapping.json"
            viewModel.setOldCompareSourceFromUri(uri, displayName)
        }
    }

    // SAF File picker for comparison: New Mapping
    val newComparePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val displayName = queryDisplayName(context, uri) ?: "new_mapping.json"
            viewModel.setNewCompareSourceFromUri(uri, displayName)
        }
    }

    // Handle back button navigation
    BackHandler {
        if (showDiagnosticsScreen) {
            viewModel.closeDiagnostics()
        } else if (showSettingsSheet) {
            viewModel.closeSettings()
        } else if (currentTab == AppTab.TOOLS && toolsSearchActive) {
            toolsSearchActive = false
            toolsSearchQuery = ""
        } else if (currentTab == AppTab.PROFILE && profileSearchActive) {
            profileSearchActive = false
            profileSearchQuery = ""
        } else if (searchQuery.isNotEmpty()) {
            viewModel.clearSearch()
        } else if (currentTab != AppTab.FLAGS) {
            viewModel.selectTab(AppTab.FLAGS)
        } else {
            (context as? ComponentActivity)?.finish()
        }
    }

    // Collect UI events (Toast, Native Share)
    LaunchedEffect(Unit) {
        viewModel.uiEvents.collect { event ->
            when (event) {
                is UiEvent.ShowToast -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                }
                is UiEvent.ShareText -> {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, event.text)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, event.title))
                }
                is UiEvent.ShareFile -> {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = event.mimeType
                        putExtra(Intent.EXTRA_STREAM, event.uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, event.title))
                }
            }
        }
    }

    val activeScreenTarget = when {
        showDiagnosticsScreen || showSettingsSheet -> AppScreenTarget.SETTINGS
        currentTab == AppTab.HOME -> AppScreenTarget.HOME
        currentTab == AppTab.FLAGS -> AppScreenTarget.FLAGS
        currentTab == AppTab.TOOLS -> AppScreenTarget.TOOLS
        currentTab == AppTab.PROFILE -> AppScreenTarget.PROFILE
        else -> AppScreenTarget.GLOBAL
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(resolvedTheme.background),
        containerColor = resolvedTheme.background,
        topBar = {
            val showTopSearch = showSettingsSheet || showDiagnosticsScreen || currentTab != AppTab.HOME
            StickyTopHeader(
                showSearchButton = showTopSearch,
                onSearchClick = {
                    if (showDiagnosticsScreen) {
                        viewModel.closeDiagnostics()
                        viewModel.selectTab(AppTab.FLAGS)
                    } else if (showSettingsSheet) {
                        viewModel.closeSettings()
                        viewModel.selectTab(AppTab.FLAGS)
                    } else {
                        when (currentTab) {
                            AppTab.HOME -> Unit
                            AppTab.FLAGS -> viewModel.selectTab(AppTab.FLAGS)
                            AppTab.TOOLS -> {
                                toolsSearchActive = !toolsSearchActive
                                if (!toolsSearchActive) toolsSearchQuery = ""
                            }
                            AppTab.PROFILE -> {
                                profileSearchActive = !profileSearchActive
                                if (!profileSearchActive) profileSearchQuery = ""
                            }
                        }
                    }
                },
                onSettingsClick = {
                    if (showSettingsSheet) {
                        viewModel.closeSettings()
                    } else {
                        viewModel.openSettings()
                    }
                },
                directUnreadCount = directUnreadCount,
                onDirectClick = { directViewModel.openDirect() }
            )
        },
        bottomBar = {
            StickyBottomNavBar(
                selectedTab = currentTab,
                onTabSelected = { tab ->
                    if (showSettingsSheet) {
                        viewModel.closeSettings()
                    }
                    viewModel.selectTab(tab)
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        ThemedScreenBackground(
            target = activeScreenTarget,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (showDiagnosticsScreen) {
                PerformanceDiagnosticsScreen(
                    viewModel = viewModel,
                    onBack = { viewModel.closeDiagnostics() }
                )
            } else if (showSettingsSheet) {
                SettingsScreen(
                    viewModel = viewModel,
                    themeViewModel = themeViewModel,
                    onClose = { viewModel.closeSettings() },
                    onOpenMetaToolsUsers = { directViewModel.openUsersHub() }
                )
            } else {
                when (currentTab) {
                    AppTab.HOME -> HomeScreen(viewModel = viewModel, devOptionsViewModel = devOptionsViewModel)
                    AppTab.FLAGS -> FlagsScreen(viewModel = viewModel)
                    AppTab.TOOLS -> ToolsScreen(
                        viewModel = viewModel,
                        onPickOldFile = {
                            oldComparePickerLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                        },
                        onPickNewFile = {
                            newComparePickerLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                        },
                        searchActive = toolsSearchActive,
                        searchQuery = toolsSearchQuery,
                        onSearchQueryChange = { toolsSearchQuery = it },
                        onCloseSearch = {
                            toolsSearchActive = false
                            toolsSearchQuery = ""
                        }
                    )
                    AppTab.PROFILE -> ProfileScreen(
                        viewModel = viewModel,
                        searchActive = profileSearchActive,
                        searchQuery = profileSearchQuery,
                        onSearchQueryChange = { profileSearchQuery = it },
                        onCloseSearch = {
                            profileSearchActive = false
                            profileSearchQuery = ""
                        },
                        onOpenSettings = { viewModel.openSettings() }
                    )
                }
            }
        }
    }

    // Mapping Source Selector Dialog
    if (showSourceDialog) {
        MappingSourceDialog(
            currentSource = mappingSource,
            hasCustomMapping = hasCustomMapping,
            onDismiss = { viewModel.closeSourceDialog() },
            onImportClick = {
                filePickerLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
            },
            onSwitchToCustom = {
                viewModel.switchToCustomMapping()
            },
            onRestoreBuiltIn = {
                viewModel.restoreBuiltInMapping()
            }
        )
    }

    if (showMergeMappingDialog) {
        MergeMappingDialog(
            viewModel = viewModel,
            onDismiss = { viewModel.closeMergeMappingDialog() }
        )
    }

    if (isDevOptionsOpen) {
        DevOptionsScreen(
            viewModel = devOptionsViewModel,
            onClose = { devOptionsViewModel.closeDeveloperOptions() }
        )
    }

    if (isDirectOpen) {
        DirectRootOverlay(
            viewModel = directViewModel,
            onClose = { directViewModel.closeOverlay() }
        )
    }
    }
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String? {
    if (uri.scheme == "content") {
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) {
                        return cursor.getString(index)
                    }
                }
            }
        } catch (_: Exception) {
        }
    }
    return uri.path?.substringAfterLast('/')
}
