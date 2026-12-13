package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.MetaConfigParser
import com.example.model.AppScreenTarget
import com.example.model.CatalogFlagItem
import com.example.model.CompareScopeMode
import com.example.model.ComparisonFilterConfig
import com.example.model.ComparisonReport
import com.example.model.MappingAnalyticsSummaryMetrics
import com.example.ui.theme.LocalMetaTheme
import com.example.ui.theme.ScreenThemeScope
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MappingCompareControlsAndHandoffBar(
    filterConfig: ComparisonFilterConfig,
    savedPresets: List<ComparisonFilterConfig>,
    onUpdateFilterConfig: (ComparisonFilterConfig) -> Unit,
    onResetFilters: () -> Unit,
    onSavePreset: (String) -> Unit,
    onApplyPreset: (ComparisonFilterConfig) -> Unit,
    onDeletePreset: (String) -> Unit,
    onRevalidateMapping: () -> Unit,
    onExportValidationReport: () -> Unit,
    onSendToBackupUpdater: () -> Unit
) {
    val theme = LocalMetaTheme.current
    var showAdvancedFilterDialog by remember { mutableStateOf(false) }
    var showSavePresetDialog by remember { mutableStateOf(false) }

    val hasActiveScope = filterConfig.scopeMode != CompareScopeMode.ALL_CHANGES ||
        filterConfig.hideUnchanged ||
        filterConfig.includedCategories.isNotEmpty() ||
        filterConfig.excludedCategories.isNotEmpty() ||
        filterConfig.excludedUniversalNames.isNotEmpty() ||
        filterConfig.compareCodesOnly ||
        filterConfig.compareNamesOnly

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(theme.cardRadius))
            .background(theme.cardContainerColor())
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Primary action row: Filter Config, Re-validate, Export Validation, Integrate Backup Updater
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SmallControlPill(
                label = if (hasActiveScope) "Scope & Filters (Active)" else "Scope & Filters",
                icon = Icons.Default.FilterAlt,
                accent = if (hasActiveScope) theme.warningColor else theme.accent,
                onClick = { showAdvancedFilterDialog = true },
                testTag = "button_compare_scope_filters"
            )
            SmallControlPill(
                label = "Re-validate",
                icon = Icons.Default.Refresh,
                accent = theme.infoColor,
                onClick = onRevalidateMapping,
                testTag = "button_revalidate_mapping"
            )
            SmallControlPill(
                label = "Validation Report",
                icon = Icons.Default.Download,
                accent = theme.textPrimary,
                onClick = onExportValidationReport,
                testTag = "button_export_validation_report"
            )
            SmallControlPill(
                label = "Backup Updater",
                icon = Icons.Default.SystemUpdateAlt,
                accent = theme.successColor,
                onClick = onSendToBackupUpdater,
                testTag = "button_integrate_backup_updater"
            )
        }

        // Scope Mode quick strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompareScopeMode.entries.forEach { mode ->
                val sel = filterConfig.scopeMode == mode
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (sel) theme.accentContainer else theme.inputBackground)
                        .border(1.dp, if (sel) theme.accent else theme.border, RoundedCornerShape(6.dp))
                        .clickable { onUpdateFilterConfig(filterConfig.copy(scopeMode = mode)) }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = mode.label,
                        color = if (sel) theme.accent else theme.textSecondary,
                        fontSize = theme.scaledSp(10.5f),
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
            if (hasActiveScope) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(theme.errorContainer)
                        .border(1.dp, theme.errorColor.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                        .clickable(onClick = onResetFilters)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(text = "Reset", color = theme.errorColor, fontSize = theme.scaledSp(10.5f), fontWeight = FontWeight.Bold)
                }
            }
        }

        if (savedPresets.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Presets:", color = theme.textTertiary, fontSize = theme.scaledSp(10.5f), fontWeight = FontWeight.SemiBold)
                savedPresets.forEach { preset ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(theme.inputBackground)
                            .border(1.dp, theme.border, RoundedCornerShape(6.dp))
                            .clickable { onApplyPreset(preset) }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(preset.name, color = theme.textPrimary, fontSize = theme.scaledSp(10.5f))
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Delete preset",
                            tint = theme.textTertiary,
                            modifier = Modifier
                                .size(12.dp)
                                .clickable { onDeletePreset(preset.id) }
                        )
                    }
                }
            }
        }
    }

    if (showAdvancedFilterDialog) {
        AdvancedComparisonFilterDialog(
            current = filterConfig,
            onDismiss = { showAdvancedFilterDialog = false },
            onApply = { updated ->
                onUpdateFilterConfig(updated)
                showAdvancedFilterDialog = false
            },
            onSavePresetClick = { updated ->
                onUpdateFilterConfig(updated)
                showAdvancedFilterDialog = false
                showSavePresetDialog = true
            },
            onReset = {
                onResetFilters()
                showAdvancedFilterDialog = false
            }
        )
    }

    if (showSavePresetDialog) {
        var presetName by remember { mutableStateOf("") }
        Dialog(onDismissRequest = { showSavePresetDialog = false }) {
            ScreenThemeScope(AppScreenTarget.DIALOGS) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.dialogRadius)),
                    colors = CardDefaults.cardColors(containerColor = theme.dialog),
                    shape = RoundedCornerShape(theme.dialogRadius)
                ) {
                    Column(modifier = Modifier.padding(theme.dialogPadding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Save Filter Preset", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(15f))
                        OutlinedTextField(
                            value = presetName,
                            onValueChange = { presetName = it },
                            label = { Text("Preset Name", fontSize = theme.scaledSp(11f)) },
                            placeholder = { Text("e.g. Reels & Stories Only", fontSize = theme.scaledSp(12f)) },
                            singleLine = true,
                            colors = theme.outlinedFieldColors(theme.inputBackground),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { showSavePresetDialog = false }) { Text("Cancel", color = theme.textSecondary) }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    onSavePreset(presetName)
                                    showSavePresetDialog = false
                                },
                                colors = theme.primaryButtonColors(),
                                shape = RoundedCornerShape(theme.buttonRadius)
                            ) { Text("Save", fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdvancedComparisonFilterDialog(
    current: ComparisonFilterConfig,
    onDismiss: () -> Unit,
    onApply: (ComparisonFilterConfig) -> Unit,
    onSavePresetClick: (ComparisonFilterConfig) -> Unit,
    onReset: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val theme = LocalMetaTheme.current
            var draft by remember(current) { mutableStateOf(current) }
            var ignoredFlagsText by remember(current) {
                mutableStateOf(current.excludedUniversalNames.joinToString(", "))
            }
            var catFilterQuery by remember { mutableStateOf("") }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.dialogRadius)),
                colors = CardDefaults.cardColors(containerColor = theme.dialog),
                shape = RoundedCornerShape(theme.dialogRadius)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(theme.dialogPadding)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Comparison Filters", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(15.5f))
                        IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close", tint = theme.textSecondary) }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Hide Unchanged Flags", color = theme.textPrimary, fontSize = theme.scaledSp(12f))
                        Switch(checked = draft.hideUnchanged, onCheckedChange = { draft = draft.copy(hideUnchanged = it) }, colors = theme.switchColors())
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Compare Codes Only", color = theme.textPrimary, fontSize = theme.scaledSp(12f))
                        Switch(
                            checked = draft.compareCodesOnly,
                            onCheckedChange = { draft = draft.copy(compareCodesOnly = it, compareNamesOnly = if (it) false else draft.compareNamesOnly) },
                            colors = theme.switchColors()
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Compare Names Only", color = theme.textPrimary, fontSize = theme.scaledSp(12f))
                        Switch(
                            checked = draft.compareNamesOnly,
                            onCheckedChange = { draft = draft.copy(compareNamesOnly = it, compareCodesOnly = if (it) false else draft.compareCodesOnly) },
                            colors = theme.switchColors()
                        )
                    }

                    OutlinedTextField(
                        value = ignoredFlagsText,
                        onValueChange = { ignoredFlagsText = it },
                        label = { Text("Ignore Specific Flag Names (comma-separated)", fontSize = theme.scaledSp(11f)) },
                        minLines = 2,
                        maxLines = 3,
                        colors = theme.outlinedFieldColors(theme.inputBackground),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Include Specific Categories (${draft.includedCategories.size} selected, empty = All)", color = theme.textSecondary, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = catFilterQuery,
                        onValueChange = { catFilterQuery = it },
                        placeholder = { Text("Filter categories...", fontSize = theme.scaledSp(11.5f)) },
                        singleLine = true,
                        colors = theme.outlinedFieldColors(theme.inputBackground),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 160.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        MetaConfigParser.CATEGORY_NAMES.filter {
                            catFilterQuery.isBlank() || it.contains(catFilterQuery.trim(), ignoreCase = true)
                        }.forEach { cat ->
                            val inc = draft.includedCategories.contains(cat)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (inc) theme.accentContainer else theme.inputBackground)
                                    .clickable {
                                        val next = if (inc) draft.includedCategories - cat else draft.includedCategories + cat
                                        draft = draft.copy(includedCategories = next)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(cat, color = if (inc) theme.accent else theme.textPrimary, fontSize = theme.scaledSp(11.5f))
                                if (inc) Icon(Icons.Default.CheckCircle, contentDescription = null, tint = theme.accent, modifier = Modifier.size(15.dp))
                            }
                        }
                    }

                    val finalized = draft.copy(
                        excludedUniversalNames = ignoredFlagsText.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onReset, shape = RoundedCornerShape(theme.buttonRadius), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset", fontSize = theme.scaledSp(11.5f))
                        }
                        OutlinedButton(onClick = { onSavePresetClick(finalized) }, shape = RoundedCornerShape(theme.buttonRadius), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Save Preset", fontSize = theme.scaledSp(11.5f))
                        }
                    }
                    Button(
                        onClick = { onApply(finalized) },
                        colors = theme.primaryButtonColors(),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Apply Comparison Filters", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MappingAnalyticsSummaryDashboard(
    report: ComparisonReport,
    metrics: MappingAnalyticsSummaryMetrics?,
    onSelectCategoryInCatalog: (String) -> Unit,
    onOpenFlagDetail: (CatalogFlagItem) -> Unit,
    onCopyCategoryFlags: (String) -> Unit,
    onExportCategory: (String) -> Unit,
    onFilterByNamespace: (String) -> Unit
) {
    val theme = LocalMetaTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (metrics != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(theme.cardRadius))
                    .background(theme.cardContainerColor())
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "MAPPING ANALYTICS DASHBOARD",
                        color = theme.accent,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(11.5f),
                        fontWeight = FontWeight.Bold
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (metrics.validationErrorsCount > 0) theme.warningContainer else theme.accentContainer)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = metrics.completionStatus,
                            color = if (metrics.validationErrorsCount > 0) theme.warningColor else theme.accent,
                            fontSize = theme.scaledSp(10f),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Core Count Grid
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatTile("Old Universal", "${metrics.oldUniversalCount}", theme.textSecondary, Modifier.weight(1f))
                    StatTile("New Universal", "${metrics.newUniversalCount}", theme.textPrimary, Modifier.weight(1f))
                    StatTile("Old Sub-Flags", "${metrics.oldSubFlagCount}", theme.textSecondary, Modifier.weight(1f))
                    StatTile("New Sub-Flags", "${metrics.newSubFlagCount}", theme.textPrimary, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatTile("+ New", "${metrics.newUniversalCountDelta} / ${metrics.newSubFlagsCount}", theme.successColor, Modifier.weight(1f))
                    StatTile("- Removed", "${metrics.removedUniversalCount} / ${metrics.removedSubFlagsCount}", theme.errorColor, Modifier.weight(1f))
                    StatTile("~ Modified", "${metrics.modifiedUniversalCount} / ${metrics.modifiedSubFlagsCount}", theme.updatedColor, Modifier.weight(1f))
                    StatTile("Unchanged", "${metrics.unchangedUniversalCount}", theme.textSecondary, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatTile(
                        label = "Total Growth %",
                        value = String.format(Locale.US, "%+.1f%%", metrics.totalMappingGrowthPercent),
                        color = if (metrics.totalMappingGrowthPercent >= 0f) theme.successColor else theme.errorColor,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Sub-Flag Growth %",
                        value = String.format(Locale.US, "%+.1f%%", metrics.subFlagGrowthPercent),
                        color = if (metrics.subFlagGrowthPercent >= 0f) theme.successColor else theme.errorColor,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Change Rate %",
                        value = String.format(Locale.US, "%.1f%%", metrics.mappingChangePercent),
                        color = theme.infoColor,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatTile("Add : Remove", metrics.addedToRemovedRatioText, theme.accent, Modifier.weight(1f))
                    StatTile("Coverage %", String.format(Locale.US, "%.1f%%", metrics.mappingCoveragePercent), theme.successColor, Modifier.weight(1f))
                    StatTile("Potential Renames", "${metrics.potentialRenamesCount}", theme.warningColor, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatTile("Duplicates", "${metrics.duplicateCount}", if (metrics.duplicateCount > 0) theme.warningColor else theme.textSecondary, Modifier.weight(1f))
                    StatTile("Validation Errors", "${metrics.validationErrorsCount}", if (metrics.validationErrorsCount > 0) theme.errorColor else theme.successColor, Modifier.weight(1f))
                }
            }
        }

        // Reuse existing rich category breakdown & top-changed charts
        MappingAnalyticsSection(
            report = report,
            onSelectCategoryInCatalog = onSelectCategoryInCatalog,
            onOpenFlagDetail = onOpenFlagDetail,
            onCopyCategoryFlags = onCopyCategoryFlags,
            onExportCategory = onExportCategory,
            onFilterByNamespace = onFilterByNamespace
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(theme.inputBackground)
            .border(1.dp, theme.border, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            color = color,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = theme.scaledSp(12f),
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = theme.textTertiary,
            fontSize = theme.scaledSp(9.5f),
            maxLines = 1
        )
    }
}

@Composable
private fun SmallControlPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(theme.buttonRadius))
            .background(theme.inputBackground)
            .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(theme.buttonRadius))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(14.dp))
        Text(text = label, color = accent, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}
