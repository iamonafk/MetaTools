package com.example.ui.components.flags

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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.FlagsStudioEngine
import com.example.model.*
import com.example.ui.theme.LocalMetaTheme
import com.example.ui.theme.ScreenThemeScope

@Composable
fun FlagsInspectorSheet(
    runtimeView: UniversalFlagRuntimeView,
    allCategories: List<String>,
    historyEntries: List<FlagsHistoryEntry>,
    favoriteSubKeys: Set<String>,
    onDismiss: () -> Unit,
    onEnableAllCompatible: () -> Unit,
    onDisableAllCompatible: () -> Unit,
    onInvertBooleans: () -> Unit,
    onResetAll: () -> Unit,
    onToggleFavorite: () -> Unit,
    onTogglePin: () -> Unit,
    onReassignCategory: (String) -> Unit,
    onRestoreOriginalCategory: () -> Unit,
    onToggleSubBoolean: (SubFlagRuntimeState) -> Unit,
    onEditSubFlag: (SubFlagRuntimeState) -> Unit,
    onResetSubFlag: (SubFlagRuntimeState) -> Unit,
    onToggleFavoriteSub: (SubFlagRuntimeState) -> Unit,
    onCopyText: (String, String) -> Unit,
    onShareText: (String, String) -> Unit,
    onSaveFavoriteMeta: (String, String) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val theme = LocalMetaTheme.current
            var showDiffOnly by remember { mutableStateOf(false) }
            var showCategoryPicker by remember { mutableStateOf(false) }
            var showFlagHistory by remember { mutableStateOf(false) }
            var labelInput by remember(runtimeView.favoriteLabel) { mutableStateOf(runtimeView.favoriteLabel ?: "") }
            var noteInput by remember(runtimeView.favoriteNote) { mutableStateOf(runtimeView.favoriteNote ?: "") }

            val flagHistory = remember(historyEntries, runtimeView.flag.code) {
                historyEntries.filter { it.universalCode == runtimeView.flag.code }.take(25)
            }
            val visibleSubs = remember(runtimeView.subFlags, showDiffOnly) {
                if (showDiffOnly) runtimeView.subFlags.filter { it.isModified } else runtimeView.subFlags
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(theme.background.copy(alpha = 0.72f))
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.92f)
                        .clip(RoundedCornerShape(theme.dialogRadius))
                        .background(theme.dialog)
                        .border(1.dp, theme.border, RoundedCornerShape(theme.dialogRadius))
                        .padding(14.dp)
                        .testTag("flags_inspector_dialog")
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Flag Inspector",
                                    color = theme.accent,
                                    fontFamily = theme.fontHeading,
                                    fontSize = theme.scaledSp(13f),
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                StatusPill(text = runtimeView.derivedStatus.label, color = theme.accent)
                                if (runtimeView.hasBackupSourceBadge) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    StatusPill(text = "BACKUP", color = theme.infoColor)
                                }
                            }
                            Text(
                                text = runtimeView.flag.name,
                                color = theme.textPrimary,
                                fontFamily = theme.fontFlagName,
                                fontSize = theme.scaledSp(15f),
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Parent ID: ${runtimeView.flag.code} • ${runtimeView.effectiveCategory} • ${runtimeView.totalSubFlagCount} child param(s)",
                                color = theme.textSecondary,
                                fontFamily = theme.fontFlagCode,
                                fontSize = theme.scaledSp(11.5f)
                            )
                        }
                        Row {
                            IconButton(onClick = onToggleFavorite) {
                                Icon(
                                    imageVector = if (runtimeView.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                                    contentDescription = "Favorite flag",
                                    tint = if (runtimeView.isFavorite) theme.warningColor else theme.textSecondary
                                )
                            }
                            IconButton(onClick = onTogglePin) {
                                Icon(
                                    imageVector = Icons.Default.PushPin,
                                    contentDescription = "Pin flag",
                                    tint = if (runtimeView.isPinned) theme.accent else theme.textSecondary
                                )
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("close_inspector_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close inspector",
                                    tint = theme.textPrimary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Stats Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.card)
                            .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        InspectorStat("Sub-Flags", "${runtimeView.totalSubFlagCount}", theme.textPrimary)
                        InspectorStat("Enabled", "${runtimeView.enabledCount}", theme.successColor)
                        InspectorStat("Disabled", "${runtimeView.disabledCount}", theme.textSecondary)
                        InspectorStat("Modified", "${runtimeView.modifiedCount}", theme.updatedColor)
                        InspectorStat("Typed", "${runtimeView.nonBooleanCount}", theme.infoColor)
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Actions Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        QuickStudioChip("Enable Compat", theme.successColor, onEnableAllCompatible, "inspector_enable_btn")
                        QuickStudioChip("Disable Compat", theme.textSecondary, onDisableAllCompatible, "inspector_disable_btn")
                        QuickStudioChip("Invert Bools", theme.infoColor, onInvertBooleans, "inspector_invert_btn")
                        QuickStudioChip("Reset Flag", theme.warningColor, onResetAll, "inspector_reset_btn")
                        QuickStudioChip(
                            if (showDiffOnly) "Show All Params" else "Original vs Current",
                            theme.accent,
                            { showDiffOnly = !showDiffOnly },
                            "inspector_diff_toggle"
                        )
                        QuickStudioChip(
                            "Copy All Subs",
                            theme.textSecondary,
                            {
                                val text = runtimeView.subFlags.joinToString("\n") { it.subName }
                                onCopyText(text, "Copied ${runtimeView.subFlags.size} sub-flag name(s)")
                            },
                            "inspector_copy_all_subs_btn"
                        )
                        QuickStudioChip("Category", theme.textSecondary, { showCategoryPicker = !showCategoryPicker }, "inspector_cat_btn")
                        QuickStudioChip("History (${flagHistory.size})", theme.textSecondary, { showFlagHistory = !showFlagHistory }, "inspector_hist_btn")
                        QuickStudioChip(
                            "Export Details",
                            theme.accent,
                            {
                                val report = FlagsStudioEngine.exportSingleFlagDetails(runtimeView)
                                onShareText(report, "Share ${runtimeView.flag.name} Details")
                            },
                            "inspector_export_btn"
                        )
                    }

                    // Category Reassignment Accordion
                    if (showCategoryPicker) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(theme.card)
                                .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                                .padding(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Reassign Category (Current: ${runtimeView.effectiveCategory})",
                                    color = theme.textPrimary,
                                    fontFamily = theme.fontBody,
                                    fontSize = theme.scaledSp(12f),
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (runtimeView.effectiveCategory != runtimeView.flag.category) {
                                    TextButton(onClick = {
                                        onRestoreOriginalCategory()
                                        showCategoryPicker = false
                                    }) {
                                        Text("Restore Default", color = theme.accent, fontSize = theme.scaledSp(11f))
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                allCategories.forEach { cat ->
                                    QuickStudioChip(
                                        label = cat,
                                        color = if (cat == runtimeView.effectiveCategory) theme.accent else theme.textSecondary,
                                        onClick = {
                                            onReassignCategory(cat)
                                            showCategoryPicker = false
                                        },
                                        testTag = "reassign_cat_$cat"
                                    )
                                }
                            }
                        }
                    }

                    // Favorite label & note inline editor
                    if (runtimeView.isFavorite) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = labelInput,
                                onValueChange = { labelInput = it },
                                label = { Text("Label", fontSize = theme.scaledSp(11f)) },
                                singleLine = true,
                                colors = theme.outlinedFieldColors(),
                                modifier = Modifier.weight(0.4f)
                            )
                            OutlinedTextField(
                                value = noteInput,
                                onValueChange = { noteInput = it },
                                label = { Text("Note", fontSize = theme.scaledSp(11f)) },
                                singleLine = true,
                                colors = theme.outlinedFieldColors(),
                                modifier = Modifier.weight(0.6f)
                            )
                            IconButton(
                                onClick = { onSaveFavoriteMeta(labelInput, noteInput) },
                                modifier = Modifier.testTag("save_fav_meta_btn")
                            ) {
                                Icon(Icons.Default.Check, contentDescription = "Save note", tint = theme.successColor)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = theme.divider)
                    Spacer(modifier = Modifier.height(6.dp))

                    // Body: Either Flag History or Sub-Flags List
                    if (showFlagHistory) {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (flagHistory.isEmpty()) {
                                item {
                                    Text(
                                        text = "No modification history recorded yet for this flag.",
                                        color = theme.textSecondary,
                                        fontSize = theme.scaledSp(12.5f),
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            } else {
                                items(flagHistory, key = { it.id }) { h ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(theme.card)
                                            .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                                            .padding(10.dp)
                                    ) {
                                        Text(
                                            text = "${h.operation.label} • ${h.subName ?: h.universalName}",
                                            color = theme.textPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = theme.scaledSp(12f)
                                        )
                                        Text(
                                            text = "${h.previousValueSummary} → ${h.newValueSummary}",
                                            color = theme.textSecondary,
                                            fontFamily = theme.fontFlagCode,
                                            fontSize = theme.scaledSp(11f)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("inspector_subflags_list"),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (visibleSubs.isEmpty()) {
                                item {
                                    Text(
                                        text = if (showDiffOnly) "No modified sub-flags on this flag." else "This universal flag has no mapped sub-flags.",
                                        color = theme.textSecondary,
                                        fontSize = theme.scaledSp(12.5f),
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            } else {
                                items(visibleSubs, key = { "${it.parentCode}_${it.subCode}" }) { sf ->
                                    val subKey = "${sf.parentCode}::${sf.subCode}"
                                    StudioSubFlagRow(
                                        subState = sf,
                                        showSubCode = true,
                                        isHighlighted = sf.isModified,
                                        isSelectionMode = false,
                                        isSelected = false,
                                        isFavorite = favoriteSubKeys.contains(subKey),
                                        onToggleSelect = {},
                                        onToggleBoolean = { onToggleSubBoolean(sf) },
                                        onEditValue = { onEditSubFlag(sf) },
                                        onResetSub = { onResetSubFlag(sf) },
                                        onToggleFavoriteSub = { onToggleFavoriteSub(sf) },
                                        onCopyName = { onCopyText(sf.subName, "Copied sub-flag name") },
                                        onCopyCode = { onCopyText(sf.subCode, "Copied sub-flag code") },
                                        onShare = { onShareText("${sf.subName} (${sf.subCode}) = ${sf.effectiveValue?.displayValue ?: "Unset"}", "Share Sub-Flag") }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InspectorStat(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    val theme = LocalMetaTheme.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            color = color,
            fontFamily = theme.fontHeading,
            fontSize = theme.scaledSp(14f),
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            color = theme.textTertiary,
            fontFamily = theme.fontBody,
            fontSize = theme.scaledSp(10f)
        )
    }
}
