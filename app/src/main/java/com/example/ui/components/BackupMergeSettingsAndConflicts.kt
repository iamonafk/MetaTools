package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.BackupConflictItem
import com.example.model.BackupConflictRule
import com.example.model.BackupMergePreset
import com.example.model.BackupMergeResult
import com.example.model.BackupMergeRuleConfig
import com.example.model.BackupMergeSourceFile
import com.example.model.BackupMergeStrategy
import com.example.model.BackupStateFilter
import com.example.model.BackupValueType
import com.example.ui.components.flags.QuickStudioChip
import com.example.ui.components.flags.StatusPill
import com.example.ui.theme.LocalMetaTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackupMergeSettingsSection(
    files: List<BackupMergeSourceFile>,
    config: BackupMergeRuleConfig,
    availableCategories: List<String>,
    presets: List<BackupMergePreset>,
    onSelectStrategy: (BackupMergeStrategy) -> Unit,
    onSelectPriorityFile: (String?) -> Unit,
    onSelectGlobalConflictRule: (BackupConflictRule) -> Unit,
    onSelectStateFilter: (BackupStateFilter) -> Unit,
    onToggleExcludedCategory: (String) -> Unit,
    onToggleIncludedCategory: (String) -> Unit,
    onSetPerFileStrategy: (String, BackupMergeStrategy?) -> Unit,
    onSavePreset: (String) -> Unit,
    onApplyPreset: (BackupMergePreset) -> Unit,
    onDeletePreset: (String) -> Unit,
    onRunMerge: () -> Unit
) {
    val theme = LocalMetaTheme.current
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var presetName by remember { mutableStateOf("") }
    var showPerFileOverrides by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Strategy Selector Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
            shape = RoundedCornerShape(theme.cardRadius)
        ) {
            Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "MERGE STRATEGY",
                    color = theme.accent,
                    fontFamily = theme.fontCategoryHeader,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BackupMergeStrategy.entries.forEach { strat ->
                        val active = config.strategy == strat
                        QuickStudioChip(
                            label = strat.label,
                            color = if (active) theme.accent else theme.textSecondary,
                            onClick = { onSelectStrategy(strat) },
                            testTag = "merge_strategy_${strat.name}"
                        )
                    }
                }
                Text(
                    text = config.strategy.description,
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(11.5f)
                )

                if (config.strategy == BackupMergeStrategy.SELECTED_FILE_PRIORITY ||
                    config.globalConflictRule == BackupConflictRule.KEEP_SELECTED_FILE
                ) {
                    HorizontalDivider(color = theme.border)
                    Text("Priority Source File:", color = theme.textPrimary, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        files.filter { it.isValid }.forEach { f ->
                            QuickStudioChip(
                                label = f.effectiveName,
                                color = if (config.selectedPriorityFileId == f.id) theme.infoColor else theme.textSecondary,
                                onClick = { onSelectPriorityFile(f.id) },
                                testTag = "merge_priority_file_${f.id}"
                            )
                        }
                    }
                }
            }
        }

        // Conflict Default Rule Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
            shape = RoundedCornerShape(theme.cardRadius)
        ) {
            Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "DEFAULT CONFLICT RULE",
                    color = theme.accent,
                    fontFamily = theme.fontCategoryHeader,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        BackupConflictRule.KEEP_FIRST,
                        BackupConflictRule.KEEP_LAST,
                        BackupConflictRule.KEEP_SELECTED_FILE,
                        BackupConflictRule.KEEP_EXISTING,
                        BackupConflictRule.USE_NEWEST_TIMESTAMP,
                        BackupConflictRule.ASK_EVERY_CONFLICT,
                        BackupConflictRule.MERGE_NON_CONFLICTING,
                        BackupConflictRule.SKIP_ENTRY
                    ).forEach { rule ->
                        QuickStudioChip(
                            label = rule.label,
                            color = if (config.globalConflictRule == rule) theme.warningColor else theme.textSecondary,
                            onClick = { onSelectGlobalConflictRule(rule) },
                            testTag = "merge_default_rule_${rule.name}"
                        )
                    }
                }
            }
        }

        // State & Category Scope Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
            shape = RoundedCornerShape(theme.cardRadius)
        ) {
            Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "SETTING STATE & CATEGORY SCOPE",
                    color = theme.accent,
                    fontFamily = theme.fontCategoryHeader,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BackupStateFilter.entries.forEach { sf ->
                        QuickStudioChip(
                            label = sf.label,
                            color = if (config.stateFilter == sf) theme.infoColor else theme.textSecondary,
                            onClick = { onSelectStateFilter(sf) },
                            testTag = "merge_state_filter_${sf.name}"
                        )
                    }
                }
                if (availableCategories.isNotEmpty()) {
                    Text(
                        text = "Include Only Categories (empty = all):",
                        color = theme.textSecondary,
                        fontSize = theme.scaledSp(11.5f)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableCategories.forEach { cat ->
                            val inc = config.includedCategories.contains(cat)
                            QuickStudioChip(
                                label = if (inc) "$cat ✓" else cat,
                                color = if (inc) theme.successColor else theme.textSecondary,
                                onClick = { onToggleIncludedCategory(cat) },
                                testTag = "merge_inc_cat_$cat"
                            )
                        }
                    }
                    Text(
                        text = "Exclude Categories:",
                        color = theme.textSecondary,
                        fontSize = theme.scaledSp(11.5f)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableCategories.forEach { cat ->
                            val excl = config.excludedCategories.contains(cat)
                            QuickStudioChip(
                                label = if (excl) "$cat ✕" else cat,
                                color = if (excl) theme.errorColor else theme.textSecondary,
                                onClick = { onToggleExcludedCategory(cat) },
                                testTag = "merge_excl_cat_$cat"
                            )
                        }
                    }
                }
            }
        }

        // Per-file strategy overrides (expandable)
        if (files.size >= 2) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
                colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
                shape = RoundedCornerShape(theme.cardRadius)
            ) {
                Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PER-FILE STRATEGY OVERRIDES",
                            color = theme.textTertiary,
                            fontFamily = theme.fontCategoryHeader,
                            fontSize = theme.scaledSp(11f),
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(onClick = { showPerFileOverrides = !showPerFileOverrides }) {
                            Text(if (showPerFileOverrides) "Hide" else "Configure", color = theme.accent)
                        }
                    }
                    if (showPerFileOverrides) {
                        files.filter { it.isValid }.forEach { f ->
                            val current = config.perFileStrategies[f.id]
                            Text(
                                text = "${f.effectiveName}: ${current?.label ?: "Use global (${config.strategy.label})"}",
                                color = theme.textPrimary,
                                fontSize = theme.scaledSp(12f),
                                fontWeight = FontWeight.Medium
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                QuickStudioChip(
                                    label = "Global",
                                    color = if (current == null) theme.accent else theme.textSecondary,
                                    onClick = { onSetPerFileStrategy(f.id, null) },
                                    testTag = "merge_pf_global_${f.id}"
                                )
                                listOf(
                                    BackupMergeStrategy.COMBINE_ALL_UNIQUE,
                                    BackupMergeStrategy.ONLY_NEW_UNIVERSAL,
                                    BackupMergeStrategy.ONLY_NEW_SUBFLAGS,
                                    BackupMergeStrategy.KEEP_EXISTING_ADD_NEW
                                ).forEach { strat ->
                                    QuickStudioChip(
                                        label = strat.label,
                                        color = if (current == strat) theme.infoColor else theme.textSecondary,
                                        onClick = { onSetPerFileStrategy(f.id, strat) },
                                        testTag = "merge_pf_${f.id}_${strat.name}"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Saved Rule Presets Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
            shape = RoundedCornerShape(theme.cardRadius)
        ) {
            Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SAVED MERGE PRESETS (${presets.size})",
                        color = theme.textTertiary,
                        fontFamily = theme.fontCategoryHeader,
                        fontSize = theme.scaledSp(11f),
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(
                        onClick = {
                            presetName = ""
                            showSavePresetDialog = true
                        },
                        border = BorderStroke(1.dp, theme.border),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.testTag("merge_save_preset_btn")
                    ) {
                        Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp), tint = theme.accent)
                        Spacer(Modifier.width(4.dp))
                        Text("Save", fontSize = theme.scaledSp(11.5f), color = theme.accent)
                    }
                }
                presets.forEach { preset ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(preset.name, color = theme.textPrimary, fontSize = theme.scaledSp(12.5f), fontWeight = FontWeight.SemiBold)
                            Text("${preset.config.strategy.label} • ${preset.config.globalConflictRule.label}", color = theme.textSecondary, fontSize = theme.scaledSp(11f))
                        }
                        TextButton(onClick = { onApplyPreset(preset) }) {
                            Text("Apply", color = theme.accent)
                        }
                        IconButton(onClick = { onDeletePreset(preset.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete preset", tint = theme.errorColor, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Strategy Summary & Run Action
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.accentBorder, RoundedCornerShape(theme.cardRadius)),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
            shape = RoundedCornerShape(theme.cardRadius)
        ) {
            Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Strategy Summary: ${config.strategy.label} • Rule: ${config.globalConflictRule.label} • State: ${config.stateFilter.label}",
                    color = theme.textPrimary,
                    fontSize = theme.scaledSp(12f),
                    fontWeight = FontWeight.Medium
                )
                Button(
                    onClick = onRunMerge,
                    enabled = files.any { it.isValid },
                    colors = theme.primaryButtonColors(),
                    shape = RoundedCornerShape(theme.buttonRadius),
                    modifier = Modifier.fillMaxWidth().testTag("merge_run_preview_btn")
                ) {
                    Text("Run Merge & Analyze Conflicts", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showSavePresetDialog) {
        AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            containerColor = theme.dialog,
            shape = RoundedCornerShape(theme.dialogRadius),
            title = { Text("Save Merge Rule Preset", color = theme.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text("Preset Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSavePreset(presetName)
                        showSavePresetDialog = false
                    },
                    colors = theme.primaryButtonColors()
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSavePresetDialog = false }) { Text("Cancel", color = theme.textSecondary) }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackupMergeConflictsSection(
    result: BackupMergeResult?,
    onApplyRuleToAll: (BackupConflictRule) -> Unit,
    onResolveConflict: (conflictId: String, rule: BackupConflictRule, chosenFileId: String?, manualRaw: String?, manualType: BackupValueType?) -> Unit
) {
    val theme = LocalMetaTheme.current
    var showUnresolvedOnly by remember { mutableStateOf(false) }
    var manualTarget by remember { mutableStateOf<BackupConflictItem?>(null) }
    var manualInput by remember { mutableStateOf("") }

    if (result == null) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
            shape = RoundedCornerShape(theme.cardRadius)
        ) {
            Text(
                text = "Run a merge first to detect duplicates and conflicts across your selected backups.",
                color = theme.textSecondary,
                modifier = Modifier.padding(20.dp),
                fontSize = theme.scaledSp(13f)
            )
        }
        return
    }

    val conflicts = remember(result, showUnresolvedOnly) {
        if (showUnresolvedOnly) result.conflicts.filter { !it.isResolved } else result.conflicts
    }
    val resolvedCount = result.conflicts.count { it.isResolved }
    val unresolvedCount = result.conflicts.count { !it.isResolved }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Summary & Apply-All Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
            shape = RoundedCornerShape(theme.cardRadius)
        ) {
            Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CONFLICT RESOLUTION",
                        color = theme.accent,
                        fontFamily = theme.fontCategoryHeader,
                        fontSize = theme.scaledSp(11f),
                        fontWeight = FontWeight.Bold
                    )
                    StatusPill(
                        text = "$resolvedCount resolved • $unresolvedCount unresolved",
                        color = if (unresolvedCount == 0) theme.successColor else theme.warningColor
                    )
                }
                Text(
                    text = "Apply one rule to all ${result.conflicts.size} conflict(s):",
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(11.5f)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        BackupConflictRule.KEEP_FIRST,
                        BackupConflictRule.KEEP_LAST,
                        BackupConflictRule.KEEP_EXISTING,
                        BackupConflictRule.USE_NEWEST_TIMESTAMP,
                        BackupConflictRule.ASK_EVERY_CONFLICT,
                        BackupConflictRule.SKIP_ENTRY
                    ).forEach { rule ->
                        QuickStudioChip(
                            label = rule.label,
                            color = if (rule.isDestructive) theme.warningColor else theme.infoColor,
                            onClick = { onApplyRuleToAll(rule) },
                            testTag = "conflict_apply_all_${rule.name}"
                        )
                    }
                    QuickStudioChip(
                        label = if (showUnresolvedOnly) "Unresolved Only ✓" else "Unresolved Only",
                        color = if (showUnresolvedOnly) theme.errorColor else theme.textSecondary,
                        onClick = { showUnresolvedOnly = !showUnresolvedOnly },
                        testTag = "conflict_filter_unresolved"
                    )
                }
            }
        }

        if (conflicts.isEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
                colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
                shape = RoundedCornerShape(theme.cardRadius)
            ) {
                Text(
                    text = if (showUnresolvedOnly) "All conflicts are resolved!" else "No conflicting values detected across your backup files.",
                    color = theme.successColor,
                    modifier = Modifier.padding(20.dp),
                    fontWeight = FontWeight.Medium,
                    fontSize = theme.scaledSp(13f)
                )
            }
        } else {
            conflicts.take(150).forEach { item ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            theme.cardBorderWidth,
                            if (item.isResolved) theme.border else theme.warningColor,
                            RoundedCornerShape(theme.cardRadius)
                        ),
                    colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
                    shape = RoundedCornerShape(theme.cardRadius)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${item.parentFlagName}${if (item.parentFlagCode.isNotBlank()) " (${item.parentFlagCode})" else ""}",
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = theme.scaledSp(12.5f)
                                )
                                Text(
                                    text = "${item.scope.label}: ${item.subFlagName ?: item.reliableKey} • ${item.category}",
                                    color = theme.textSecondary,
                                    fontSize = theme.scaledSp(11f)
                                )
                            }
                            StatusPill(
                                text = if (item.isResolved) "Resolved: ${item.resolvedDisplayValue}" else "Unresolved",
                                color = if (item.isResolved) theme.successColor else theme.errorColor
                            )
                        }

                        if (item.note.isNotBlank()) {
                            Text(item.note, color = theme.warningColor, fontSize = theme.scaledSp(11f))
                        }

                        HorizontalDivider(color = theme.border)
                        item.options.forEach { opt ->
                            val isChosen = item.chosenSourceFileId == opt.sourceFileId && item.isResolved
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "#${opt.sourcePriority + 1} ${opt.sourceFileName} [${opt.valueType.label}]",
                                        color = theme.textSecondary,
                                        fontSize = theme.scaledSp(10.5f)
                                    )
                                    Text(
                                        text = opt.displayValue,
                                        color = if (isChosen) theme.successColor else theme.textPrimary,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = theme.scaledSp(12f),
                                        fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        onResolveConflict(
                                            item.conflictId,
                                            BackupConflictRule.KEEP_SELECTED_FILE,
                                            opt.sourceFileId,
                                            null,
                                            null
                                        )
                                    }
                                ) {
                                    Text(if (isChosen) "Selected ✓" else "Use This", color = if (isChosen) theme.successColor else theme.accent)
                                }
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            QuickStudioChip(
                                label = "Manual Value",
                                color = theme.infoColor,
                                onClick = {
                                    manualTarget = item
                                    manualInput = item.options.firstOrNull()?.displayValue.orEmpty()
                                },
                                testTag = "conflict_manual_${item.conflictId}"
                            )
                            QuickStudioChip(
                                label = "Skip Entry",
                                color = theme.errorColor,
                                onClick = {
                                    onResolveConflict(item.conflictId, BackupConflictRule.SKIP_ENTRY, null, null, null)
                                },
                                testTag = "conflict_skip_${item.conflictId}"
                            )
                        }
                    }
                }
            }
            if (conflicts.size > 150) {
                Text(
                    text = "Showing first 150 of ${conflicts.size} conflicts. Use 'Apply one rule to all' above to resolve in bulk.",
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(11.5f)
                )
            }
        }
    }

    manualTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { manualTarget = null },
            containerColor = theme.dialog,
            shape = RoundedCornerShape(theme.dialogRadius),
            title = { Text("Manual Value Override", color = theme.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${target.parentFlagName} → ${target.subFlagName ?: target.reliableKey}",
                        color = theme.textSecondary,
                        fontSize = theme.scaledSp(12f)
                    )
                    OutlinedTextField(
                        value = manualInput,
                        onValueChange = { manualInput = it },
                        label = { Text("Value (true/false, number, text, null)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResolveConflict(target.conflictId, BackupConflictRule.MANUAL_VALUE, null, manualInput, null)
                        manualTarget = null
                    },
                    colors = theme.primaryButtonColors()
                ) { Text("Apply Value") }
            },
            dismissButton = {
                TextButton(onClick = { manualTarget = null }) { Text("Cancel", color = theme.textSecondary) }
            }
        )
    }
}
