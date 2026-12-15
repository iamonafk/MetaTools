package com.example.ui.components.flags

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FlagsStudioEngine
import com.example.model.*
import com.example.ui.theme.LocalMetaTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FlagsFavoritesView(
    favoriteViews: List<UniversalFlagRuntimeView>,
    pinnedCodes: Set<String>,
    recentlyViewedCodes: List<String>,
    recentlyEnabledCodes: List<String>,
    recentlyDisabledCodes: List<String>,
    recentlyResetCodes: List<String>,
    preferences: FlagsStudioPreferences,
    expandedFlagCodes: Set<String>,
    selectedUniversalCodes: Set<String>,
    selectedSubKeys: Set<String>,
    favoriteSubKeys: Set<String>,
    isSelectionMode: Boolean,
    onToggleExpand: (String) -> Unit,
    onInspectFlag: (UniversalFlag) -> Unit,
    onEnableUniversal: (UniversalFlag) -> Unit,
    onDisableUniversal: (UniversalFlag) -> Unit,
    onResetUniversal: (UniversalFlag) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleSelect: (String) -> Unit,
    onToggleSubSelect: (String, String) -> Unit,
    onToggleSubBoolean: (UniversalFlag, SubFlagRuntimeState) -> Unit,
    onEditSubValue: (UniversalFlag, SubFlagRuntimeState) -> Unit,
    onResetSub: (UniversalFlag, SubFlagRuntimeState) -> Unit,
    onToggleFavoriteSub: (UniversalFlag, SubFlagRuntimeState) -> Unit,
    onCopyText: (String, String) -> Unit,
    onShareText: (String, String) -> Unit,
    onExportFavorites: () -> Unit,
    onImportFavorites: () -> Unit,
    onBulkEnableFavorites: () -> Unit,
    onBulkDisableFavorites: () -> Unit,
    onOpenCodeByInspector: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    val ordered = remember(favoriteViews, pinnedCodes) {
        favoriteViews.sortedWith(compareByDescending<UniversalFlagRuntimeView> { pinnedCodes.contains(it.flag.code) }.thenBy { it.flag.name })
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("flags_favorites_list"),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "fav_header_dash") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(theme.cardRadius))
                    .background(theme.cardContainerColor())
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Favorites & Quick Access (${ordered.size})",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(14.5f),
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        QuickStudioChip("Export Favs", theme.accent, onExportFavorites, "export_favs_btn")
                        QuickStudioChip("Import Favs", theme.infoColor, onImportFavorites, "import_favs_btn")
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QuickStudioChip("Enable Favorites", theme.successColor, onBulkEnableFavorites, "bulk_enable_favs")
                    QuickStudioChip("Disable Favorites", theme.textSecondary, onBulkDisableFavorites, "bulk_disable_favs")
                }

                if (recentlyViewedCodes.isNotEmpty() || recentlyEnabledCodes.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Quick Activity Jump (Viewed: ${recentlyViewedCodes.size} • Enabled: ${recentlyEnabledCodes.size} • Disabled: ${recentlyDisabledCodes.size} • Reset: ${recentlyResetCodes.size})",
                        color = theme.textSecondary,
                        fontSize = theme.scaledSp(11f)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        recentlyViewedCodes.take(8).forEach { code ->
                            QuickStudioChip("Inspect $code", theme.accent, { onOpenCodeByInspector(code) }, "recent_jump_$code")
                        }
                    }
                }
            }
        }

        if (ordered.isEmpty()) {
            item(key = "fav_empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Star any Universal Flag or Sub-Flag to pin it here for instant access.",
                        color = theme.textSecondary,
                        fontSize = theme.scaledSp(13f)
                    )
                }
            }
        } else {
            items(ordered, key = { "fav_${it.flag.code}" }) { view ->
                FlagsStudioCard(
                    runtimeView = view,
                    preferences = preferences,
                    isExpanded = expandedFlagCodes.contains(view.flag.code),
                    isSelectionMode = isSelectionMode,
                    isSelected = selectedUniversalCodes.contains(view.flag.code),
                    selectedSubKeys = selectedSubKeys,
                    favoriteSubKeys = favoriteSubKeys,
                    onToggleExpand = { onToggleExpand(view.flag.code) },
                    onToggleSelect = { onToggleSelect(view.flag.code) },
                    onToggleSubSelect = { s -> onToggleSubSelect(view.flag.code, s) },
                    onEnableUniversal = { onEnableUniversal(view.flag) },
                    onDisableUniversal = { onDisableUniversal(view.flag) },
                    onResetUniversal = { onResetUniversal(view.flag) },
                    onToggleFavorite = { onToggleFavorite(view.flag.code) },
                    onTogglePin = { onTogglePin(view.flag.code) },
                    onInspect = { onInspectFlag(view.flag) },
                    onToggleSubBoolean = { sf -> onToggleSubBoolean(view.flag, sf) },
                    onEditSubValue = { sf -> onEditSubValue(view.flag, sf) },
                    onResetSub = { sf -> onResetSub(view.flag, sf) },
                    onToggleFavoriteSub = { sf -> onToggleFavoriteSub(view.flag, sf) },
                    onCopyUniversalName = { onCopyText(view.flag.name, "Copied universal flag name") },
                    onCopyUniversalCode = { onCopyText(view.flag.code, "Copied universal code") },
                    onCopySubName = { sf -> onCopyText(sf.subName, "Copied sub-flag name") },
                    onCopySubCode = { sf -> onCopyText(sf.subCode, "Copied sub-flag code") },
                    onShareFlag = { onShareText("${view.flag.name} (${view.flag.code})", "Share Universal Flag") },
                    onShareSubFlag = { sf -> onShareText("${sf.subName} (${sf.subCode})", "Share Sub-Flag") },
                    showCategoryPill = true
                )
            }
        }
    }
}

@Composable
fun FlagsRecentlyModifiedView(
    modifiedViews: List<UniversalFlagRuntimeView>,
    preferences: FlagsStudioPreferences,
    expandedFlagCodes: Set<String>,
    selectedUniversalCodes: Set<String>,
    selectedSubKeys: Set<String>,
    favoriteSubKeys: Set<String>,
    isSelectionMode: Boolean,
    onToggleExpand: (String) -> Unit,
    onInspectFlag: (UniversalFlag) -> Unit,
    onEnableUniversal: (UniversalFlag) -> Unit,
    onDisableUniversal: (UniversalFlag) -> Unit,
    onResetUniversal: (UniversalFlag) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleSelect: (String) -> Unit,
    onToggleSubSelect: (String, String) -> Unit,
    onToggleSubBoolean: (UniversalFlag, SubFlagRuntimeState) -> Unit,
    onEditSubValue: (UniversalFlag, SubFlagRuntimeState) -> Unit,
    onResetSub: (UniversalFlag, SubFlagRuntimeState) -> Unit,
    onToggleFavoriteSub: (UniversalFlag, SubFlagRuntimeState) -> Unit,
    onCopyText: (String, String) -> Unit,
    onShareText: (String, String) -> Unit,
    onCompareOriginalVsCurrent: () -> Unit,
    onResetAllModified: () -> Unit,
    onExportModified: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("flags_recent_modified_list"),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "mod_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(theme.cardRadius))
                    .background(theme.cardContainerColor())
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                    .padding(12.dp)
            ) {
                Text(
                    text = "Recently Modified Flags (${modifiedViews.size})",
                    color = theme.textPrimary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(14.5f),
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QuickStudioChip("Compare Original vs Current", theme.accent, onCompareOriginalVsCurrent, "compare_orig_curr_btn")
                    QuickStudioChip("Export Modified", theme.infoColor, onExportModified, "export_modified_btn")
                    if (modifiedViews.isNotEmpty()) {
                        QuickStudioChip("Reset All Modified", theme.warningColor, onResetAllModified, "reset_all_modified_btn")
                    }
                }
            }
        }

        if (modifiedViews.isEmpty()) {
            item(key = "mod_empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No modified flags in this session yet. Toggle switches or edit values to track changes here.",
                        color = theme.textSecondary,
                        fontSize = theme.scaledSp(13f)
                    )
                }
            }
        } else {
            items(modifiedViews, key = { "mod_${it.flag.code}" }) { view ->
                FlagsStudioCard(
                    runtimeView = view,
                    preferences = preferences,
                    isExpanded = expandedFlagCodes.contains(view.flag.code),
                    isSelectionMode = isSelectionMode,
                    isSelected = selectedUniversalCodes.contains(view.flag.code),
                    selectedSubKeys = selectedSubKeys,
                    favoriteSubKeys = favoriteSubKeys,
                    onToggleExpand = { onToggleExpand(view.flag.code) },
                    onToggleSelect = { onToggleSelect(view.flag.code) },
                    onToggleSubSelect = { s -> onToggleSubSelect(view.flag.code, s) },
                    onEnableUniversal = { onEnableUniversal(view.flag) },
                    onDisableUniversal = { onDisableUniversal(view.flag) },
                    onResetUniversal = { onResetUniversal(view.flag) },
                    onToggleFavorite = { onToggleFavorite(view.flag.code) },
                    onTogglePin = { onTogglePin(view.flag.code) },
                    onInspect = { onInspectFlag(view.flag) },
                    onToggleSubBoolean = { sf -> onToggleSubBoolean(view.flag, sf) },
                    onEditSubValue = { sf -> onEditSubValue(view.flag, sf) },
                    onResetSub = { sf -> onResetSub(view.flag, sf) },
                    onToggleFavoriteSub = { sf -> onToggleFavoriteSub(view.flag, sf) },
                    onCopyUniversalName = { onCopyText(view.flag.name, "Copied universal flag name") },
                    onCopyUniversalCode = { onCopyText(view.flag.code, "Copied universal code") },
                    onCopySubName = { sf -> onCopyText(sf.subName, "Copied sub-flag name") },
                    onCopySubCode = { sf -> onCopyText(sf.subCode, "Copied sub-flag code") },
                    onShareFlag = { onShareText("${view.flag.name} (${view.flag.code})", "Share Universal Flag") },
                    onShareSubFlag = { sf -> onShareText("${sf.subName} (${sf.subCode})", "Share Sub-Flag") },
                    showCategoryPill = true
                )
            }
        }
    }
}

@Composable
fun FlagsHistoryView(
    historyEntries: List<FlagsHistoryEntry>,
    savedFilterOp: FlagsHistoryOperation?,
    snapshots: List<FlagsSnapshotRecord>,
    canUndo: Boolean,
    canRedo: Boolean,
    confirmClearHistory: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSaveFilterOp: (FlagsHistoryOperation?) -> Unit,
    onRevertEntry: (FlagsHistoryEntry) -> Unit,
    onVerifyIntegrity: () -> String,
    onClearHistory: () -> Unit,
    onCreateSnapshot: (String) -> Unit,
    onRestoreSnapshot: (FlagsSnapshotRecord) -> Unit,
    onCompareSnapshot: (FlagsSnapshotRecord) -> Unit,
    onExportHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    var snapshotLabel by remember { mutableStateOf("") }
    var integrityStatus by remember { mutableStateOf<String?>(null) }
    var showConfirmClear by remember { mutableStateOf(false) }

    val visibleEntries = remember(historyEntries, savedFilterOp) {
        if (savedFilterOp == null) historyEntries else historyEntries.filter { it.operation == savedFilterOp }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("flags_history_list"),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "hist_controls") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(theme.cardRadius))
                    .background(theme.cardContainerColor())
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "History & Recovery Snapshots",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(14.5f),
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.size(32.dp).testTag("history_undo_btn")) {
                            Icon(Icons.Default.Undo, contentDescription = "Undo", tint = if (canUndo) theme.accent else theme.textTertiary)
                        }
                        IconButton(onClick = onRedo, enabled = canRedo, modifier = Modifier.size(32.dp).testTag("history_redo_btn")) {
                            Icon(Icons.Default.Redo, contentDescription = "Redo", tint = if (canRedo) theme.accent else theme.textTertiary)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = snapshotLabel,
                        onValueChange = { snapshotLabel = it },
                        label = { Text("Snapshot Name") },
                        singleLine = true,
                        colors = theme.outlinedFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            onCreateSnapshot(snapshotLabel)
                            snapshotLabel = ""
                        },
                        colors = theme.primaryButtonColors(),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.testTag("create_snapshot_btn")
                    ) {
                        Text("Save Snapshot", fontSize = theme.scaledSp(11.5f))
                    }
                }

                if (snapshots.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Saved Snapshots (${snapshots.size})", color = theme.textSecondary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(11.5f))
                    snapshots.take(5).forEach { snap ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(theme.cardHover)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(snap.label, color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(12f))
                                Text("${snap.modifiedCount} modified param(s)", color = theme.textSecondary, fontSize = theme.scaledSp(10.5f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                QuickStudioChip("Compare", theme.infoColor, { onCompareSnapshot(snap) }, "cmp_snap_${snap.id}")
                                QuickStudioChip("Restore", theme.accent, { onRestoreSnapshot(snap) }, "restore_snap_${snap.id}")
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QuickStudioChip("Export History", theme.accent, onExportHistory, "export_history_btn")
                    QuickStudioChip("Verify Integrity", theme.successColor, { integrityStatus = onVerifyIntegrity() }, "verify_hist_btn")
                    QuickStudioChip(
                        "Clear History",
                        theme.errorColor,
                        { if (confirmClearHistory) showConfirmClear = true else onClearHistory() },
                        "clear_hist_btn"
                    )
                }

                if (integrityStatus != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(integrityStatus!!, color = theme.successColor, fontSize = theme.scaledSp(11.5f))
                }

                if (showConfirmClear) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Clear all history entries?", color = theme.errorColor, fontSize = theme.scaledSp(12f))
                        TextButton(onClick = { onClearHistory(); showConfirmClear = false }) { Text("Confirm", color = theme.errorColor) }
                        TextButton(onClick = { showConfirmClear = false }) { Text("Cancel", color = theme.textSecondary) }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QuickStudioChip("All", if (savedFilterOp == null) theme.accent else theme.textSecondary, { onSaveFilterOp(null) }, "hflt_all")
                    listOf(
                        FlagsHistoryOperation.ENABLE,
                        FlagsHistoryOperation.DISABLE,
                        FlagsHistoryOperation.EDIT_VALUE,
                        FlagsHistoryOperation.RESET,
                        FlagsHistoryOperation.BULK_ENABLE,
                        FlagsHistoryOperation.IMPORT
                    ).forEach { op ->
                        QuickStudioChip(op.label, if (savedFilterOp == op) theme.accent else theme.textSecondary, { onSaveFilterOp(op) }, "hflt_${op.name}")
                    }
                }
            }
        }

        items(visibleEntries, key = { it.id }) { entry ->
            val df = SimpleDateFormat("MMM dd HH:mm:ss", Locale.US)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(theme.cardContainerColor())
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(8.dp))
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        StatusPill(
                            text = if (entry.isUndone) "${entry.operation.label} (Undone)" else entry.operation.label,
                            color = if (entry.isUndone) theme.textTertiary else theme.accent
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = df.format(Date(entry.timestamp)),
                            color = theme.textTertiary,
                            fontSize = theme.scaledSp(10.5f)
                        )
                    }
                    if (!entry.subCode.isNullOrBlank() && !entry.isUndone) {
                        QuickStudioChip("Revert", theme.warningColor, { onRevertEntry(entry) }, "revert_${entry.id}")
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = entry.universalName,
                    color = theme.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = theme.scaledSp(12.5f)
                )
                if (!entry.subName.isNullOrBlank()) {
                    Text(
                        text = "${entry.subName} (${entry.subCode ?: ""})",
                        color = theme.textSecondary,
                        fontSize = theme.scaledSp(11f)
                    )
                }
                Text(
                    text = "${entry.previousValueSummary} → ${entry.newValueSummary}",
                    color = theme.accent,
                    fontFamily = theme.fontFlagCode,
                    fontSize = theme.scaledSp(11f)
                )
            }
        }
    }
}

@Composable
fun FlagsAnalyticsView(
    analytics: FlagsAnalyticsReport?,
    onRefreshAnalytics: () -> Unit,
    onExportAnalytics: () -> Unit,
    onJumpToCategory: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("flags_analytics_list"),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (analytics == null) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = theme.progressActive)
                }
            }
            return@LazyColumn
        }

        item(key = "analytics_summary") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(theme.cardRadius))
                    .background(theme.cardContainerColor())
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Flags Studio Analytics",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(15f),
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        QuickStudioChip("Refresh", theme.textSecondary, onRefreshAnalytics, "refresh_analytics_btn")
                        QuickStudioChip("Export", theme.accent, onExportAnalytics, "export_analytics_btn")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    AnalyticsTile("Universal", "${analytics.totalUniversalFlags}", theme.textPrimary)
                    AnalyticsTile("Sub-Flags", "${analytics.totalSubFlags}", theme.textPrimary)
                    AnalyticsTile("Enabled", "${analytics.enabledSubFlags}", theme.successColor)
                    AnalyticsTile("Disabled", "${analytics.disabledSubFlags}", theme.textSecondary)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    AnalyticsTile("Modified U", "${analytics.modifiedUniversalFlags}", theme.updatedColor)
                    AnalyticsTile("Modified S", "${analytics.modifiedSubFlags}", theme.updatedColor)
                    AnalyticsTile("Favorites", "${analytics.favoriteUniversalCount}", theme.warningColor)
                    AnalyticsTile("Change %", String.format(Locale.US, "%.1f%%", analytics.changePercentage), theme.accent)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Integrity: ${analytics.integritySummary}",
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(11.5f)
                )

                // Canvas Distribution Bar
                val totalSub = analytics.totalSubFlags.coerceAtLeast(1).toFloat()
                val enRatio = analytics.enabledSubFlags / totalSub
                val disRatio = analytics.disabledSubFlags / totalSub
                val modRatio = analytics.modifiedSubFlags / totalSub
                Spacer(modifier = Modifier.height(8.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                ) {
                    drawRect(color = theme.cardHover, size = size)
                    val enW = size.width * enRatio
                    val disW = size.width * disRatio
                    val modW = size.width * modRatio
                    drawRect(color = theme.successColor, topLeft = Offset.Zero, size = Size(enW, size.height))
                    drawRect(color = theme.textTertiary, topLeft = Offset(enW, 0f), size = Size(disW, size.height))
                    drawRect(color = theme.updatedColor, topLeft = Offset(enW + disW, 0f), size = Size(modW, size.height))
                }
            }
        }

        if (analytics.mostModifiedFlags.isNotEmpty()) {
            item(key = "most_modified") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(theme.cardRadius))
                        .background(theme.cardContainerColor())
                        .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                        .padding(12.dp)
                ) {
                    Text("Most Frequently Modified", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(13.5f))
                    Spacer(modifier = Modifier.height(4.dp))
                    analytics.mostModifiedFlags.forEach { (label, cnt) ->
                        Text("• $label — ${cnt}x", color = theme.textSecondary, fontSize = theme.scaledSp(11.5f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        items(analytics.categoryBreakdown, key = { "anat_cat_${it.category}" }) { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(theme.cardContainerColor())
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(8.dp))
                    .clickable { onJumpToCategory(row.category) }
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(row.category, color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(12.5f))
                    Text(
                        "${row.universalCount} Universal • ${row.subFlagCount} Subs",
                        color = theme.textSecondary,
                        fontSize = theme.scaledSp(11f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (row.enabledCount > 0) StatusPill("En ${row.enabledCount}", theme.successColor)
                    if (row.modifiedCount > 0) StatusPill("Mod ${row.modifiedCount}", theme.updatedColor)
                }
            }
        }
    }
}

@Composable
private fun AnalyticsTile(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    val theme = LocalMetaTheme.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = color, fontFamily = theme.fontHeading, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(14.5f))
        Text(label, color = theme.textTertiary, fontSize = theme.scaledSp(10.5f))
    }
}
