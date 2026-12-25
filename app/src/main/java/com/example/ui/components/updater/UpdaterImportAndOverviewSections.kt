package com.example.ui.components.updater

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MetaToolsSharedUtils
import com.example.model.DiffStatus
import com.example.model.FontSlot
import com.example.model.SavedMappingSourceRecord
import com.example.model.StudioBackupMatchReport
import com.example.model.StudioCategoryDiffStat
import com.example.model.StudioWorkflowStep
import com.example.model.StudioWorkspaceTab
import com.example.ui.theme.LocalMetaTheme
import com.example.ui.theme.ResolvedMetaTheme
import com.example.viewmodel.MappingUpdaterUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// -----------------------------------------------------------------------------
// Shared Theme-Aware Studio Building Blocks
// -----------------------------------------------------------------------------

@Composable
fun StudioCard(
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    contentPadding: PaddingValues? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val theme = LocalMetaTheme.current
    val shape = RoundedCornerShape(theme.cardRadius)
    val pad = contentPadding ?: PaddingValues(theme.cardPadding)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = theme.cardContainerColor(),
        border = BorderStroke(theme.cardBorderWidth, borderColor ?: theme.border),
        shadowElevation = theme.cardElevation
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(pad),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

@Composable
fun StudioStatusPill(
    label: String,
    foreground: Color,
    background: Color,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(background)
            .border(0.75.dp, foreground.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = theme.textStyle(FontSlot.BODY, baseSp = 10.5f, weight = FontWeight.SemiBold, color = foreground),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun StudioMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val theme = LocalMetaTheme.current
    val shape = RoundedCornerShape((theme.cardRadius - 4.dp).coerceAtLeast(8.dp))
    Column(
        modifier = modifier
            .clip(shape)
            .background(theme.surface.copy(alpha = 0.85f))
            .border(0.75.dp, theme.border, shape)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .defaultMinSize(minHeight = 56.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = theme.textStyle(FontSlot.HEADING, baseSp = 17f, weight = FontWeight.Bold, color = accent),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            style = theme.textStyle(FontSlot.BODY, baseSp = 11f, color = theme.textSecondary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun StudioPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    val theme = LocalMetaTheme.current
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.defaultMinSize(minHeight = theme.minTouchTarget),
        shape = RoundedCornerShape(theme.buttonRadius),
        colors = ButtonDefaults.buttonColors(
            containerColor = theme.buttonBg,
            contentColor = theme.buttonContent,
            disabledContainerColor = theme.border,
            disabledContentColor = theme.textTertiary
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = theme.textStyle(FontSlot.BUTTON, baseSp = 12.5f, weight = FontWeight.SemiBold, color = if (enabled) theme.buttonContent else theme.textTertiary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun StudioSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    val theme = LocalMetaTheme.current
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.defaultMinSize(minHeight = theme.minTouchTarget),
        shape = RoundedCornerShape(theme.buttonRadius),
        border = BorderStroke(1.dp, if (enabled) theme.borderHighlight else theme.divider),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = theme.textPrimary,
            disabledContentColor = theme.textTertiary
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = theme.textStyle(FontSlot.BUTTON, baseSp = 12f, weight = FontWeight.Medium, color = if (enabled) theme.textPrimary else theme.textTertiary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun StudioFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentOverride: Color? = null
) {
    val theme = LocalMetaTheme.current
    val fg = when {
        selected && accentOverride != null -> accentOverride
        selected -> theme.onAccent
        else -> theme.textSecondary
    }
    val bg = when {
        selected && accentOverride != null -> accentOverride.copy(alpha = 0.16f)
        selected -> theme.accent
        else -> theme.surface
    }
    val border = when {
        selected && accentOverride != null -> accentOverride.copy(alpha = 0.65f)
        selected -> theme.accent
        else -> theme.border
    }
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = theme.textStyle(FontSlot.BODY, baseSp = 11.5f, weight = if (selected) FontWeight.SemiBold else FontWeight.Medium, color = fg),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

fun diffStatusColors(status: DiffStatus, theme: ResolvedMetaTheme): Pair<Color, Color> = when (status) {
    DiffStatus.NEW -> theme.successColor to theme.successColor.copy(alpha = 0.15f)
    DiffStatus.REMOVED -> theme.errorColor to theme.errorContainer
    DiffStatus.UPDATED -> theme.updatedColor to theme.updatedContainer
    DiffStatus.CODE_CHANGED -> theme.infoColor to theme.infoContainer
    DiffStatus.UNCHANGED -> theme.textSecondary to theme.surface
}

fun formatShortTimestamp(epochMs: Long): String {
    if (epochMs <= 0L) return "—"
    return SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(epochMs))
}

// -----------------------------------------------------------------------------
// Collapsible 7-Step Guided Workflow Stepper & Checklist
// -----------------------------------------------------------------------------

@Composable
fun StudioWorkflowStepperCard(
    state: MappingUpdaterUiState,
    onSelectStep: (StudioWorkflowStep) -> Unit,
    onToggleCollapsed: () -> Unit
) {
    val theme = LocalMetaTheme.current
    var showChecklist by remember { mutableStateOf(false) }
    val doneCount = state.workflowChecklist.count { it.isComplete }

    StudioCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onToggleCollapsed)
            ) {
                StudioStatusPill(
                    label = "Step ${state.currentStep.stepNumber}/7",
                    foreground = theme.accent,
                    background = theme.accentContainer
                )
                Text(
                    text = state.currentStep.fullTitle,
                    style = theme.textStyle(FontSlot.HEADING, baseSp = 13f, weight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(
                onClick = { showChecklist = !showChecklist },
                modifier = Modifier.testTag("studio_toggle_checklist_btn"),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "$doneCount/7",
                    style = theme.textStyle(FontSlot.BODY, baseSp = 11.5f, weight = FontWeight.SemiBold, color = theme.accent)
                )
            }
            IconButton(
                onClick = onToggleCollapsed,
                modifier = Modifier.size(36.dp).testTag("studio_collapse_stepper_btn")
            ) {
                Icon(
                    imageVector = if (state.isWorkflowCollapsed) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess,
                    contentDescription = if (state.isWorkflowCollapsed) "Expand workflow steps" else "Collapse workflow steps",
                    tint = theme.iconTint
                )
            }
        }

        if (!state.isWorkflowCollapsed) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val checkByStep = state.workflowChecklist.associateBy { it.step }
                StudioWorkflowStep.entries.forEach { step ->
                    val item = checkByStep[step]
                    val active = state.currentStep == step
                    val complete = item?.isComplete == true
                    val warn = item?.hasWarning == true
                    val bg = when {
                        active -> theme.accent
                        warn -> theme.warningContainer
                        complete -> theme.successColor.copy(alpha = 0.14f)
                        else -> theme.surface
                    }
                    val fg = when {
                        active -> theme.onAccent
                        warn -> theme.warningColor
                        complete -> theme.successColor
                        else -> theme.textSecondary
                    }
                    Row(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(bg)
                            .border(1.dp, if (active) theme.accent else theme.border, RoundedCornerShape(10.dp))
                            .clickable { onSelectStep(step) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("studio_step_${step.stepNumber}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(fg.copy(alpha = if (active) 0.22f else 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (complete && !active && !warn) "✓" else step.stepNumber.toString(),
                                style = theme.textStyle(FontSlot.BODY, baseSp = 10f, weight = FontWeight.Bold, color = fg)
                            )
                        }
                        Text(
                            text = step.shortLabel,
                            style = theme.textStyle(FontSlot.BODY, baseSp = 11.5f, weight = if (active) FontWeight.SemiBold else FontWeight.Medium, color = fg)
                        )
                    }
                }
            }
        }

        if (showChecklist) {
            HorizontalDivider(color = theme.divider)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                state.workflowChecklist.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelectStep(item.step) }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                item.hasWarning -> Icons.Outlined.WarningAmber
                                item.isComplete -> Icons.Outlined.CheckCircle
                                else -> Icons.Outlined.Description
                            },
                            contentDescription = null,
                            tint = when {
                                item.hasWarning -> theme.warningColor
                                item.isComplete -> theme.successColor
                                else -> theme.textTertiary
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${item.step.stepNumber}. ${item.title}",
                                style = theme.textStyle(FontSlot.BODY, baseSp = 12f, weight = FontWeight.SemiBold)
                            )
                            Text(
                                text = item.subtitle,
                                style = theme.textStyle(FontSlot.BODY, baseSp = 11f, color = theme.textSecondary),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Overview / Import / Comparison Dashboard Tab (LazyListScope)
// -----------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.updaterOverviewItems(
    state: MappingUpdaterUiState,
    isWide: Boolean,
    onRecoverDraft: () -> Unit,
    onDismissDraft: () -> Unit,
    onLoadBaselineBuiltIn: () -> Unit,
    onLoadBaselineCustom: () -> Unit,
    onPickBaselineCustom: () -> Unit,
    onRestorePreviousBaseline: () -> Unit,
    onSwapBaselineTarget: () -> Unit,
    onPickMappingFile: () -> Unit,
    onPickMultipleMappings: () -> Unit,
    onPasteMappingClipboard: () -> Unit,
    onOpenMappingTextDialog: () -> Unit,
    onLoadSavedAsTarget: (SavedMappingSourceRecord) -> Unit,
    onLoadSavedAsBaseline: (SavedMappingSourceRecord) -> Unit,
    onToggleSavedFavorite: (String) -> Unit,
    onRequestRenameSaved: (SavedMappingSourceRecord) -> Unit,
    onDeleteSaved: (String) -> Unit,
    onRerunCompare: () -> Unit,
    onPickBackupFile: () -> Unit,
    onPasteBackupClipboard: () -> Unit,
    onOpenBackupTextDialog: () -> Unit,
    onPickTemplateFile: () -> Unit,
    onClearTemplate: () -> Unit,
    onRestoreOriginalBackup: () -> Unit,
    onJumpToStatus: (DiffStatus) -> Unit,
    onJumpToCategory: (String) -> Unit,
    onSelectTab: (StudioWorkspaceTab) -> Unit
) {
    if (state.showInterruptedRecoveryBanner) {
        item(key = "recovery_banner") {
            val theme = LocalMetaTheme.current
            StudioCard(borderColor = theme.warningColor.copy(alpha = 0.65f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Restore, contentDescription = null, tint = theme.warningColor)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Interrupted Session Found", style = theme.textStyle(FontSlot.HEADING, 13.5f, FontWeight.SemiBold))
                        Text("An auto-saved draft from your previous session is ready to restore.", style = theme.textStyle(FontSlot.BODY, 11.5f, color = theme.textSecondary))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioPrimaryButton("Recover Draft", onRecoverDraft, modifier = Modifier.testTag("studio_recover_draft_btn"))
                    StudioSecondaryButton("Dismiss", onDismissDraft, modifier = Modifier.testTag("studio_dismiss_draft_btn"))
                }
            }
        }
    }

    // Step 1: Mapping Baseline + Target Import Cards
    item(key = "mapping_sources_section") {
        val theme = LocalMetaTheme.current
        var showLibrary by remember { mutableStateOf(false) }

        val baselineBlock: @Composable (Modifier) -> Unit = { mod ->
            StudioCard(modifier = mod) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Active Baseline Mapping", style = theme.textStyle(FontSlot.HEADING, 14f, FontWeight.Bold))
                    state.baselineMapping?.let { b ->
                        StudioStatusPill(b.originKind.label, theme.infoColor, theme.infoContainer)
                    }
                }
                val base = state.baselineMapping
                if (base == null) {
                    Text("Loading currently active mapping…", style = theme.textStyle(FontSlot.BODY, 12f, color = theme.textSecondary))
                } else {
                    Text(base.displayName, style = theme.textStyle(FontSlot.FLAG_NAME, 12.5f, FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        buildString {
                            append("${base.totalUniversalFlags} universal • ${base.totalSubFlags} sub-flags")
                            if (base.byteSize > 0L) append(" • ${MetaToolsSharedUtils.formatBytes(base.byteSize)}")
                            base.detectedVersion?.let { append(" • v$it") }
                        },
                        style = theme.textStyle(FontSlot.BODY, 11.5f, color = theme.textSecondary)
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioSecondaryButton("Built-In", onLoadBaselineBuiltIn, modifier = Modifier.testTag("studio_base_builtin_btn"))
                    StudioSecondaryButton("Active Custom", onLoadBaselineCustom, modifier = Modifier.testTag("studio_base_custom_btn"))
                    StudioSecondaryButton("Add Custom Mapping", onPickBaselineCustom, icon = Icons.Outlined.UploadFile, modifier = Modifier.testTag("studio_base_add_custom_btn"))
                    if (state.previousActiveName != null) {
                        StudioSecondaryButton("Previous", onRestorePreviousBaseline, icon = Icons.Outlined.History, modifier = Modifier.testTag("studio_base_prev_btn"))
                    }
                    if (state.targetMapping != null) {
                        StudioSecondaryButton("Swap A⇄B", onSwapBaselineTarget, icon = Icons.Outlined.SwapHoriz, modifier = Modifier.testTag("studio_swap_mappings_btn"))
                    }
                }
            }
        }

        val targetBlock: @Composable (Modifier) -> Unit = { mod ->
            StudioCard(modifier = mod, borderColor = if (state.targetMapping != null) theme.accentBorder else theme.border) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("New Mapping to Compare", style = theme.textStyle(FontSlot.HEADING, 14f, FontWeight.Bold))
                    val t = state.targetMapping
                    if (t != null) {
                        StudioStatusPill(t.validation.statusLabel, theme.successColor, theme.successColor.copy(alpha = 0.14f))
                    } else {
                        StudioStatusPill("Step 1", theme.accent, theme.accentContainer)
                    }
                }
                val target = state.targetMapping
                if (target == null) {
                    Text(
                        "Import a JSON mapping, raw colon text file, multiple files to merge, or a ZIP archive using Android's document picker. Comparison runs automatically.",
                        style = theme.textStyle(FontSlot.BODY, 12f, color = theme.textSecondary)
                    )
                } else {
                    Text(target.displayName, style = theme.textStyle(FontSlot.FLAG_NAME, 12.5f, FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        buildString {
                            append("${target.totalUniversalFlags} universal • ${target.totalSubFlags} sub-flags • ${MetaToolsSharedUtils.formatBytes(target.byteSize)}")
                            target.detectedVersion?.let { append(" • v$it") }
                        },
                        style = theme.textStyle(FontSlot.BODY, 11.5f, color = theme.textSecondary)
                    )
                    Text(
                        "${target.formatKind.label} • Confidence ${target.validation.confidencePercent}% • ${target.parseDurationMs} ms",
                        style = theme.textStyle(FontSlot.BODY, 11f, color = theme.textTertiary)
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioPrimaryButton(
                        text = if (target == null) "Import Mapping / ZIP" else "Replace Mapping",
                        onClick = onPickMappingFile,
                        icon = Icons.Outlined.UploadFile,
                        modifier = Modifier.testTag("studio_import_mapping_btn")
                    )
                    StudioSecondaryButton("Merge Files", onPickMultipleMappings, icon = Icons.Outlined.FolderZip, modifier = Modifier.testTag("studio_merge_mappings_btn"))
                    StudioSecondaryButton("Paste", onPasteMappingClipboard, icon = Icons.Outlined.ContentPaste, modifier = Modifier.testTag("studio_paste_mapping_btn"))
                    StudioSecondaryButton("Text Input", onOpenMappingTextDialog, icon = Icons.Outlined.EditNote, modifier = Modifier.testTag("studio_text_mapping_btn"))
                    StudioSecondaryButton("Library (${state.savedMappings.size})", { showLibrary = !showLibrary }, icon = Icons.Outlined.LibraryBooks, modifier = Modifier.testTag("studio_saved_library_btn"))
                }

                if (showLibrary) {
                    HorizontalDivider(color = theme.divider)
                    if (state.savedMappings.isEmpty()) {
                        Text("Imported mappings are cached locally (SHA-256 deduplicated) and will appear here.", style = theme.textStyle(FontSlot.BODY, 11.5f, color = theme.textSecondary))
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.savedMappings.forEach { rec ->
                                SavedMappingRow(
                                    record = rec,
                                    onLoadTarget = { onLoadSavedAsTarget(rec); showLibrary = false },
                                    onLoadBaseline = { onLoadSavedAsBaseline(rec); showLibrary = false },
                                    onToggleFavorite = { onToggleSavedFavorite(rec.id) },
                                    onRename = { onRequestRenameSaved(rec) },
                                    onDelete = { onDeleteSaved(rec.id) }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isWide) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                baselineBlock(Modifier.weight(1f))
                targetBlock(Modifier.weight(1f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                baselineBlock(Modifier.fillMaxWidth())
                targetBlock(Modifier.fillMaxWidth())
            }
        }
    }

    // Step 3: Existing Backup Import Card
    item(key = "backup_source_card") {
        val theme = LocalMetaTheme.current
        val bkp = state.backup
        StudioCard(borderColor = if (bkp != null) theme.accentBorder else theme.border) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Existing Backup File", style = theme.textStyle(FontSlot.HEADING, 14f, FontWeight.Bold))
                if (bkp != null) {
                    StudioStatusPill(bkp.detectedFormat.defaultExtension.uppercase(Locale.US), theme.infoColor, theme.infoContainer)
                } else {
                    StudioStatusPill("Step 3", theme.accent, theme.accentContainer)
                }
            }
            if (bkp == null) {
                Text(
                    "Import an Instagram .ibackup or standard JSON backup. MetaTools edits an immutable private working copy and preserves unknown keys, nested values, and _qe_overrides_ verbatim.",
                    style = theme.textStyle(FontSlot.BODY, 12f, color = theme.textSecondary)
                )
            } else {
                Text(bkp.fileName, style = theme.textStyle(FontSlot.FLAG_NAME, 12.5f, FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${bkp.validation.universalFlagCount} universal flags • ${bkp.validation.subFlagCount} sub-flags • ${MetaToolsSharedUtils.formatBytes(bkp.validation.byteSize)} • ${bkp.parseDurationMs} ms",
                    style = theme.textStyle(FontSlot.BODY, 11.5f, color = theme.textSecondary)
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (bkp.validation.hasQeOverrides) {
                        StudioStatusPill("_qe_overrides_ preserved", theme.successColor, theme.successColor.copy(alpha = 0.14f))
                    }
                    bkp.metadata.name?.let { StudioStatusPill("Name: $it", theme.textSecondary, theme.surface) }
                    bkp.metadata.version?.let { StudioStatusPill("v$it", theme.textSecondary, theme.surface) }
                    bkp.metadata.author?.let { StudioStatusPill("By $it", theme.textSecondary, theme.surface) }
                    bkp.metadata.manifestVersion?.let { StudioStatusPill("Manifest $it", theme.textSecondary, theme.surface) }
                    if (bkp.duplicateUniversalKeys.isNotEmpty()) {
                        StudioStatusPill("${bkp.duplicateUniversalKeys.size} dup keys", theme.warningColor, theme.warningContainer)
                    }
                }
            }
            state.template?.let { tmpl ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.infoContainer)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Template: ${tmpl.fileName} (${tmpl.defaultValuesByCodePair.size} defaults)",
                        style = theme.textStyle(FontSlot.BODY, 11.5f, weight = FontWeight.Medium, color = theme.infoColor),
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    TextButton(onClick = onClearTemplate, contentPadding = PaddingValues(horizontal = 6.dp)) {
                        Text("Remove", style = theme.textStyle(FontSlot.BODY, 11f, color = theme.infoColor))
                    }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StudioPrimaryButton(
                    text = if (bkp == null) "Import Backup" else "Replace Backup",
                    onClick = onPickBackupFile,
                    icon = Icons.Outlined.Backup,
                    modifier = Modifier.testTag("studio_import_backup_btn")
                )
                StudioSecondaryButton("Paste JSON", onPasteBackupClipboard, icon = Icons.Outlined.ContentPaste, modifier = Modifier.testTag("studio_paste_backup_btn"))
                StudioSecondaryButton("Text Input", onOpenBackupTextDialog, icon = Icons.Outlined.EditNote, modifier = Modifier.testTag("studio_text_backup_btn"))
                StudioSecondaryButton("Template", onPickTemplateFile, icon = Icons.Outlined.FolderOpen, modifier = Modifier.testTag("studio_import_template_btn"))
                if (bkp != null && state.overlay.hasChanges) {
                    StudioSecondaryButton("Restore Original", onRestoreOriginalBackup, icon = Icons.Outlined.Restore, modifier = Modifier.testTag("studio_restore_backup_btn"))
                }
            }
        }
    }

    // Step 2: Comparison Dashboard Summary
    state.comparison?.let { cmp ->
        item(key = "comparison_summary_card") {
            val theme = LocalMetaTheme.current
            val s = cmp.summary
            StudioCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Comparison Summary", style = theme.textStyle(FontSlot.HEADING, 14.5f, FontWeight.Bold))
                        Text(
                            "${s.validationStatusLabel} • Confidence ${s.confidencePercent}% • ${s.durationMs} ms",
                            style = theme.textStyle(FontSlot.BODY, 11f, color = theme.textSecondary)
                        )
                    }
                    IconButton(onClick = onRerunCompare, modifier = Modifier.testTag("studio_recompare_btn")) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Re-run mapping comparison", tint = theme.iconTint)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioMetricTile("New Flags", "+${s.newUniversalCount}", theme.successColor, Modifier.weight(1f)) { onJumpToStatus(DiffStatus.NEW) }
                    StudioMetricTile("New Subs", "+${s.newSubFlagCount}", theme.successColor, Modifier.weight(1f)) { onSelectTab(StudioWorkspaceTab.SUBFLAGS) }
                    StudioMetricTile("Updated", "${s.updatedUniversalCount}", theme.updatedColor, Modifier.weight(1f)) { onJumpToStatus(DiffStatus.UPDATED) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioMetricTile("Code Changed", "${s.codeChangedUniversalCount}", theme.infoColor, Modifier.weight(1f)) { onJumpToStatus(DiffStatus.CODE_CHANGED) }
                    StudioMetricTile("Removed", "-${s.removedUniversalCount}", theme.errorColor, Modifier.weight(1f)) { onJumpToStatus(DiffStatus.REMOVED) }
                    StudioMetricTile("Unchanged", "${s.unchangedUniversalCount}", theme.textSecondary, Modifier.weight(1f)) { onJumpToStatus(DiffStatus.UNCHANGED) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioMetricTile("Dup Flags", "${s.duplicateUniversalCount}", theme.warningColor, Modifier.weight(1f)) { onSelectTab(StudioWorkspaceTab.CONFLICTS) }
                    StudioMetricTile("Conflicts", "${s.conflictCount}", if (s.conflictCount > 0) theme.warningColor else theme.successColor, Modifier.weight(1f)) { onSelectTab(StudioWorkspaceTab.CONFLICTS) }
                    StudioMetricTile("Empty Params", "${s.emptyParameterCount}", theme.textSecondary, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioPrimaryButton("Review New Flags", { onJumpToStatus(DiffStatus.NEW) }, icon = Icons.Outlined.CompareArrows, modifier = Modifier.weight(1f).testTag("studio_review_new_btn"))
                    if (state.totalConflictsCount > 0) {
                        StudioSecondaryButton("Conflicts (${state.totalConflictsCount})", { onSelectTab(StudioWorkspaceTab.CONFLICTS) }, icon = Icons.Outlined.WarningAmber)
                    }
                }
            }
        }
    }

    // Backup Analysis & Coverage Ring Chart
    state.matchReport?.let { report ->
        item(key = "backup_match_card") {
            BackupCoverageCard(report = report, onJumpToValues = { onSelectTab(StudioWorkspaceTab.VALUES) })
        }
    }

    // Category Comparison Horizontal Bar Chart
    state.comparison?.let { cmp ->
        val topCategories = cmp.categoryStats
            .filter { it.newUniversalCount > 0 || it.updatedUniversalCount > 0 || it.removedUniversalCount > 0 }
            .sortedByDescending { it.newUniversalCount + it.updatedUniversalCount + it.removedUniversalCount }
            .take(10)
        if (topCategories.isNotEmpty()) {
            item(key = "category_chart_card") {
                CategoryDiffChartCard(categories = topCategories, onCategoryClick = onJumpToCategory)
            }
        }
    }
}

@Composable
private fun SavedMappingRow(
    record: SavedMappingSourceRecord,
    onLoadTarget: () -> Unit,
    onLoadBaseline: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val theme = LocalMetaTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(theme.surface)
            .border(0.75.dp, theme.border, RoundedCornerShape(10.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = if (record.isFavorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                    contentDescription = "Favorite mapping source",
                    tint = if (record.isFavorite) theme.warningColor else theme.textTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(record.displayName, style = theme.textStyle(FontSlot.FLAG_NAME, 12f, FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${record.universalCount} flags • ${record.subFlagCount} subs • ${formatShortTimestamp(record.importedAt)}",
                    style = theme.textStyle(FontSlot.BODY, 10.5f, color = theme.textSecondary)
                )
            }
            IconButton(onClick = onRename, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = "Rename saved mapping", tint = theme.iconTint, modifier = Modifier.size(17.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete saved mapping", tint = theme.errorColor, modifier = Modifier.size(17.dp))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onLoadTarget, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                Text("Compare as New", style = theme.textStyle(FontSlot.BUTTON, 11.5f, FontWeight.SemiBold, color = theme.accent))
            }
            TextButton(onClick = onLoadBaseline, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                Text("Use as Baseline", style = theme.textStyle(FontSlot.BUTTON, 11.5f, color = theme.textSecondary))
            }
        }
    }
}

@Composable
private fun BackupCoverageCard(
    report: StudioBackupMatchReport,
    onJumpToValues: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val st = report.stats
    StudioCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Backup Analysis & Coverage", style = theme.textStyle(FontSlot.HEADING, 14f, FontWeight.Bold))
                Text(st.statusLabel, style = theme.textStyle(FontSlot.BODY, 11f, color = theme.textSecondary))
            }
            TextButton(onClick = onJumpToValues) {
                Text("Edit Values", style = theme.textStyle(FontSlot.BUTTON, 12f, FontWeight.SemiBold, color = theme.accent))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            CoverageRingGauge("Active Cov.", st.activeMappingCoveragePercent, theme.infoColor)
            CoverageRingGauge("New Cov.", st.newMappingCoveragePercent, theme.successColor)
            CoverageRingGauge("Mapped %", st.backupMappingCoveragePercent, theme.accent)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StudioMetricTile("Missing New U", "${st.newlyAvailableUniversalMissingCount}", theme.successColor, Modifier.weight(1f))
            StudioMetricTile("Missing New S", "${st.newlyAvailableSubMissingCount}", theme.successColor, Modifier.weight(1f))
            StudioMetricTile("Unmapped", "${st.unmappedBackupUniversalCount}", theme.warningColor, Modifier.weight(1f))
        }
        Text(
            "In active: ${st.presentInActiveMappingCount} • Only new: ${st.presentOnlyInNewMappingCount} • Enabled: ${st.enabledBooleanCount} • Disabled: ${st.disabledBooleanCount} • Non-Boolean: ${st.nonBooleanSubCount}",
            style = theme.textStyle(FontSlot.BODY, 11f, color = theme.textSecondary)
        )
    }
}

@Composable
private fun CoverageRingGauge(label: String, percent: Float, color: Color) {
    val theme = LocalMetaTheme.current
    val clamped = percent.coerceIn(0f, 100f)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(66.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(66.dp)) {
                val strokeWidth = 7.dp.toPx()
                val inset = strokeWidth / 2f
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                drawArc(
                    color = theme.progressTrack,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = (clamped / 100f) * 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
            Text(
                text = String.format(Locale.US, "%.0f%%", clamped),
                style = theme.textStyle(FontSlot.BODY, 12f, FontWeight.Bold, color = theme.textPrimary)
            )
        }
        Text(label, style = theme.textStyle(FontSlot.BODY, 10.5f, color = theme.textSecondary))
    }
}

@Composable
private fun CategoryDiffChartCard(
    categories: List<StudioCategoryDiffStat>,
    onCategoryClick: (String) -> Unit
) {
    val theme = LocalMetaTheme.current
    val maxDelta = categories.maxOfOrNull { it.newUniversalCount + it.updatedUniversalCount + it.removedUniversalCount }
        ?.coerceAtLeast(1) ?: 1

    StudioCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Top Changed Categories", style = theme.textStyle(FontSlot.HEADING, 14f, FontWeight.Bold))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("● New", style = theme.textStyle(FontSlot.BODY, 10f, color = theme.successColor))
                Text("● Upd", style = theme.textStyle(FontSlot.BODY, 10f, color = theme.updatedColor))
                Text("● Rem", style = theme.textStyle(FontSlot.BODY, 10f, color = theme.errorColor))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.forEach { cat ->
                val newFrac = cat.newUniversalCount.toFloat() / maxDelta
                val updFrac = cat.updatedUniversalCount.toFloat() / maxDelta
                val remFrac = cat.removedUniversalCount.toFloat() / maxDelta
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onCategoryClick(cat.category) }
                        .padding(vertical = 3.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(cat.category, style = theme.textStyle(FontSlot.CATEGORY_HEADER, 12f, FontWeight.Medium))
                        Text(
                            "+${cat.newUniversalCount}  ~${cat.updatedUniversalCount}  -${cat.removedUniversalCount}",
                            style = theme.textStyle(FontSlot.FLAG_CODE, 11f, color = theme.textSecondary)
                        )
                    }
                    Canvas(modifier = Modifier.fillMaxWidth().height(8.dp)) {
                        val radius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        drawRoundRect(color = theme.progressTrack, size = size, cornerRadius = radius)
                        var x = 0f
                        val newW = size.width * newFrac
                        if (newW > 0f) {
                            drawRoundRect(color = theme.successColor, topLeft = Offset(x, 0f), size = Size(newW, size.height), cornerRadius = radius)
                            x += newW
                        }
                        val updW = size.width * updFrac
                        if (updW > 0f) {
                            drawRect(color = theme.updatedColor, topLeft = Offset(x, 0f), size = Size(updW, size.height))
                            x += updW
                        }
                        val remW = size.width * remFrac
                        if (remW > 0f) {
                            drawRect(color = theme.errorColor, topLeft = Offset(x, 0f), size = Size(remW, size.height))
                        }
                    }
                }
            }
        }
    }
}
