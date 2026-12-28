package com.example.ui.screens.backupchangelog

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.BackupChangelogDefaults
import com.example.model.BackupChangelogTab
import com.example.ui.screens.tools.ToolBadgeChip
import com.example.ui.screens.tools.ToolConfirmDialog
import com.example.ui.screens.tools.ToolStatusBanner
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.BackupChangelogsViewModel

@Composable
fun BackupChangelogsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    vm: BackupChangelogsViewModel = viewModel()
) {
    val theme = LocalMetaTheme.current
    val state by vm.state.collectAsStateWithLifecycle()

    var activeTab by rememberSaveable { mutableStateOf(BackupChangelogTab.BUILDER) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var showUnsavedExitDialog by remember { mutableStateOf(false) }

    val handleBack: () -> Unit = {
        if (activeTab == BackupChangelogTab.SUGGESTIONS && state.selectedCategoryName != null) {
            vm.selectCategory(null)
        } else if (state.isDirty && !state.presets.autoSaveEnabled) {
            showUnsavedExitDialog = true
        } else {
            onBack()
        }
    }

    BackHandler(onBack = handleBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(theme.background)
    ) {
        // Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(theme.surface)
                .border(0.5.dp, theme.border)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = handleBack,
                modifier = Modifier.testTag("btn_backup_changelogs_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to Tools",
                    tint = theme.textPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Backup Changelogs",
                    color = theme.textPrimary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(16f),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${state.project.entries.size} selected • ${BackupChangelogDefaults.FIXED_CHANNEL}",
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(11f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = vm::undo, enabled = state.canUndo) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo",
                    tint = if (state.canUndo) theme.textPrimary else theme.textTertiary,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = vm::redo, enabled = state.canRedo) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Redo,
                    contentDescription = "Redo",
                    tint = if (state.canRedo) theme.textPrimary else theme.textTertiary,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = { vm.saveCurrentProjectExplicitly() }) {
                Icon(
                    imageVector = Icons.Default.Save,
                    contentDescription = "Save project",
                    tint = theme.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = { showInfoDialog = true }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                    contentDescription = "Tool info",
                    tint = theme.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Workspace Tab Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(theme.surface)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BackupChangelogTab.entries.forEach { tab ->
                val selected = activeTab == tab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) theme.accentContainer else theme.background)
                        .border(
                            width = if (selected) 1.dp else 0.5.dp,
                            color = if (selected) theme.accentBorder else theme.border,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { activeTab = tab }
                        .padding(vertical = 10.dp)
                        .testTag("tab_changelog_${tab.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    val label = if (tab == BackupChangelogTab.BUILDER && state.project.entries.isNotEmpty()) {
                        "${tab.label} (${state.project.entries.size})"
                    } else tab.label
                    Text(
                        text = label,
                        color = if (selected) theme.accent else theme.textSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Status / Error Banners
        AnimatedVisibility(visible = !state.statusMessage.isNullOrBlank()) {
            Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                ToolStatusBanner(
                    text = state.statusMessage.orEmpty(),
                    isError = false,
                    onDismiss = vm::clearMessages
                )
            }
        }
        AnimatedVisibility(visible = !state.errorMessage.isNullOrBlank()) {
            Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                ToolStatusBanner(
                    text = state.errorMessage.orEmpty(),
                    isError = true,
                    onDismiss = vm::clearMessages
                )
            }
        }

        // Main Workspace Body
        if (state.isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(color = theme.accent)
                    Text("Loading changelog database…", color = theme.textSecondary, fontSize = 13.sp)
                }
            }
        } else {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (activeTab) {
                    BackupChangelogTab.BUILDER -> BackupChangelogBuilderTab(
                        state = state,
                        vm = vm,
                        onJumpToSuggestions = { activeTab = BackupChangelogTab.SUGGESTIONS }
                    )
                    BackupChangelogTab.SUGGESTIONS -> BackupChangelogSuggestionsTab(
                        state = state,
                        vm = vm
                    )
                    BackupChangelogTab.PREVIEW -> BackupChangelogPreviewExportTab(
                        state = state,
                        vm = vm
                    )
                    BackupChangelogTab.PROJECTS -> BackupChangelogProjectsTab(
                        state = state,
                        vm = vm,
                        onOpenBuilder = { activeTab = BackupChangelogTab.BUILDER }
                    )
                }
            }
        }
    }

    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            containerColor = theme.surface,
            title = { Text("About Backup Changelogs", color = theme.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Build clean, consistently formatted release changelogs for Instagram backups using bundled suggestions, custom entries, templates, and multi-format export.",
                        color = theme.textSecondary,
                        fontSize = 13.sp
                    )
                    Text(
                        "Strictly a changelog builder — never modifies actual Instagram backup files.",
                        color = theme.accent,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ToolBadgeChip("${state.bundledDb?.categories?.size ?: 0} categories")
                        ToolBadgeChip("${state.bundledDb?.totalSuggestions ?: 0} bundled")
                    }
                    Text(
                        "Fixed Channel: ${BackupChangelogDefaults.FIXED_CHANNEL}\nAsset: ${BackupChangelogDefaults.BUNDLED_ASSET_NAME}",
                        color = theme.textTertiary,
                        fontSize = 11.5.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showInfoDialog = false }) {
                    Text("Got it", color = theme.accent)
                }
            }
        )
    }

    if (showUnsavedExitDialog) {
        ToolConfirmDialog(
            title = "Unsaved Changes",
            message = "Auto-save is turned off and you have unsaved edits. Save before leaving Backup Changelogs?",
            confirmLabel = "Save & Exit",
            onConfirm = {
                vm.saveCurrentProjectExplicitly()
                showUnsavedExitDialog = false
                onBack()
            },
            onDismiss = {
                showUnsavedExitDialog = false
                onBack()
            }
        )
    }
}
