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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MetaToolsSharedUtils
import com.example.model.AdvancedCodeToNameResult
import com.example.model.BatchConversionItem
import com.example.model.BatchItemStatus
import com.example.model.CodeToNameConversionOptions
import com.example.model.CodeToNameMappingSource
import com.example.model.JsonFormatDetectionReport
import com.example.model.ManualCodeCorrection
import com.example.model.UnmappedCodeItem
import com.example.model.AppScreenTarget
import com.example.ui.theme.LocalMetaTheme
import com.example.ui.theme.ScreenThemeScope
import java.util.Locale

@Composable
fun CodeToNameFormatDetectionCard(
    report: JsonFormatDetectionReport?,
    currentSource: CodeToNameMappingSource,
    onApplyRecommendedSource: (CodeToNameMappingSource) -> Unit,
    onRecoverBrokenJson: () -> Unit,
    hasInput: Boolean
) {
    if (!hasInput || report == null) return
    val theme = LocalMetaTheme.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
            .testTag("c2n_format_detection_card"),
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
                    text = "SMART FORMAT & SOURCE DETECTION",
                    color = theme.textTertiary,
                    fontFamily = theme.fontCategoryHeader,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(theme.infoContainer)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = report.format.label,
                        color = theme.infoColor,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(10.5f),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Text(
                text = "Keys: ${report.totalTopKeys} • Numeric Codes: ${report.numericCodeKeys} • Named: ${report.alreadyNamedKeys}" +
                    if (report.hasQeOverrides) " • _qe_overrides_" else "",
                color = theme.textSecondary,
                fontFamily = theme.fontBody,
                fontSize = theme.scaledSp(11.5f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = String.format(
                        Locale.US,
                        "Match Rate: Built-in %.0f%% | Custom %.0f%%",
                        report.builtInMatchRate,
                        report.customMatchRate
                    ),
                    color = theme.textSecondary,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(11.5f)
                )
                if (report.recommendedSource != currentSource) {
                    Text(
                        text = "Use ${report.recommendedSource.name.lowercase().replace('_', '-')}",
                        color = theme.accent,
                        fontFamily = theme.fontButton,
                        fontSize = theme.scaledSp(11.5f),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(theme.accentContainer)
                            .clickable { onApplyRecommendedSource(report.recommendedSource) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("c2n_apply_recommended_source")
                    )
                }
            }

            if (report.validationIssues.isNotEmpty()) {
                ValidationNoticeBanner(
                    title = "JSON Validation Diagnostics (${report.validationIssues.size})",
                    message = report.validationIssues.take(3).joinToString("\n"),
                    tone = BannerTone.WARNING,
                    actionLabel = "Recover Valid Entries From Broken JSON",
                    onAction = onRecoverBrokenJson,
                    testTag = "c2n_validation_warning"
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CodeToNameConversionOptionsCard(
    options: CodeToNameConversionOptions,
    availableCategories: List<String>,
    onUpdateOptions: (CodeToNameConversionOptions) -> Unit
) {
    val theme = LocalMetaTheme.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
            .testTag("c2n_options_card"),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
        shape = RoundedCornerShape(theme.cardRadius)
    ) {
        Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "PRESERVATION & CATEGORY FILTERS",
                color = theme.textTertiary,
                fontFamily = theme.fontCategoryHeader,
                fontSize = theme.scaledSp(11f),
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            )

            OptionSwitchRow(
                label = "Apply Manual Code Overrides",
                checked = options.useManualCorrections,
                onCheckedChange = { onUpdateOptions(options.copy(useManualCorrections = it)) }
            )
            OptionSwitchRow(
                label = "Preserve Unknown / Non-Flag Keys",
                checked = options.preserveUnknownProperties,
                onCheckedChange = { onUpdateOptions(options.copy(preserveUnknownProperties = it)) }
            )
            OptionSwitchRow(
                label = "Preserve Exact Original Key Order",
                checked = options.preserveKeyOrder,
                onCheckedChange = { onUpdateOptions(options.copy(preserveKeyOrder = it)) }
            )

            if (availableCategories.isNotEmpty()) {
                Text(
                    text = "Exclude Specific Categories (${options.excludeCategories.size} excluded):",
                    color = theme.textSecondary,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(11.5f)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    availableCategories.take(16).forEach { cat ->
                        val excluded = options.excludeCategories.contains(cat)
                        FilterChip(
                            selected = excluded,
                            onClick = {
                                val next = options.excludeCategories.toMutableSet()
                                if (!next.add(cat)) next.remove(cat)
                                onUpdateOptions(options.copy(excludeCategories = next))
                            },
                            label = { Text(if (excluded) "✕ $cat" else cat, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f)) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = theme.cardHover,
                                labelColor = theme.textSecondary,
                                selectedContainerColor = theme.errorContainer,
                                selectedLabelColor = theme.errorContent
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = excluded,
                                borderColor = theme.border,
                                selectedBorderColor = theme.errorColor
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OptionSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = theme.textPrimary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(12f), modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = theme.switchColors()
        )
    }
}

@Composable
fun CodeToNameConfidenceAndVerificationCard(
    advancedResult: AdvancedCodeToNameResult,
    onExportCollisions: () -> Unit,
    onCopyChecksums: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val conf = advancedResult.confidenceReport
    val ver = advancedResult.verification
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
            .testTag("c2n_confidence_verification_card"),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
        shape = RoundedCornerShape(theme.cardRadius)
    ) {
        Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        imageVector = if (ver.isVerifiedMatch) Icons.Default.Verified else Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (ver.isVerifiedMatch) theme.accent else theme.warningColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (ver.isVerifiedMatch) "COUNT & INTEGRITY VERIFIED" else "ENTRY COUNT DELTA DETECTED",
                        color = if (ver.isVerifiedMatch) theme.accent else theme.warningColor,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(11.5f),
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Copy SHA",
                    color = theme.infoColor,
                    fontFamily = theme.fontButton,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clickable(onClick = onCopyChecksums)
                        .testTag("c2n_copy_checksums")
                )
            }

            Text(
                text = "Universal Matches: Exact=${conf.exactUniversalMatches} • Manual=${conf.manualUniversalOverrides} • Ambiguous=${conf.ambiguousUniversalCodes} • Unmapped=${conf.unmappedUniversalCodes}",
                color = theme.textSecondary,
                fontFamily = theme.fontBody,
                fontSize = theme.scaledSp(11.5f)
            )
            Text(
                text = "Subflag Matches: Exact=${conf.exactSubFlagMatches} • Manual=${conf.manualSubFlagOverrides} • Ambiguous=${conf.ambiguousSubFlagCodes} • Unmapped=${conf.unmappedSubFlagCodes}",
                color = theme.textSecondary,
                fontFamily = theme.fontBody,
                fontSize = theme.scaledSp(11.5f)
            )
            Text(
                text = "Preserved: Keys ${ver.inputTopKeys}→${ver.outputTopKeys} • Nulls=${ver.nullPreservedCount} • Empties=${ver.emptyPreservedCount}\nIn SHA: ${advancedResult.inputChecksum.take(16)}… | Out SHA: ${advancedResult.outputChecksum.take(16)}…",
                color = theme.textTertiary,
                fontSize = theme.scaledSp(10.5f),
                fontFamily = theme.fontFlagCode
            )

            if (advancedResult.collisions.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.warningContainer)
                        .border(1.dp, theme.warningColor.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${advancedResult.collisions.size} mapping code collisions detected",
                        color = theme.warningColor,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(11.5f),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onExportCollisions, modifier = Modifier.testTag("c2n_export_collisions")) {
                        Text("Export", color = theme.warningColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun CodeToNameManualOverridesCard(
    corrections: List<ManualCodeCorrection>,
    unmappedItems: List<UnmappedCodeItem>,
    onAddOrUpdateCorrection: (ManualCodeCorrection) -> Unit,
    onDeleteCorrection: (String) -> Unit,
    onExportCorrections: () -> Unit
) {
    val theme = LocalMetaTheme.current
    var showAddDialog by remember { mutableStateOf(false) }
    var prefillUniCode by remember { mutableStateOf("") }
    var prefillSubCode by remember { mutableStateOf("") }
    var prefillScope by remember { mutableStateOf("UNIVERSAL") }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
            .testTag("c2n_manual_overrides_card"),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
        shape = RoundedCornerShape(theme.cardRadius)
    ) {
        Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MANUAL CODE OVERRIDES (${corrections.size})",
                    color = theme.textTertiary,
                    fontFamily = theme.fontCategoryHeader,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (corrections.isNotEmpty()) {
                        Text(
                            text = "Export JSON",
                            color = theme.infoColor,
                            fontFamily = theme.fontButton,
                            fontSize = theme.scaledSp(11.5f),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable(onClick = onExportCorrections)
                        )
                    }
                    Text(
                        text = "+ Add Override",
                        color = theme.accent,
                        fontFamily = theme.fontButton,
                        fontSize = theme.scaledSp(11.5f),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clickable {
                                prefillUniCode = ""
                                prefillSubCode = ""
                                prefillScope = "UNIVERSAL"
                                showAddDialog = true
                            }
                            .testTag("c2n_add_override")
                    )
                }
            }

            if (unmappedItems.isNotEmpty()) {
                val grouped = remember(unmappedItems) {
                    unmappedItems.groupBy { it.universalCode }.entries.take(8)
                }
                Text(
                    text = "Quick-Assign Grouped Unmapped Codes (${unmappedItems.size} items):",
                    color = theme.textSecondary,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(11f)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    grouped.forEach { (uCode, list) ->
                        val first = list.first()
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(theme.cardHover)
                                .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                                .clickable {
                                    prefillScope = if (first.isUniversalUnmapped) "UNIVERSAL" else "SUBFLAG"
                                    prefillUniCode = uCode
                                    prefillSubCode = if (first.isUniversalUnmapped) "" else (first.subFlagCode ?: "")
                                    showAddDialog = true
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (first.isUniversalUnmapped) "Uni $uCode (${list.size})" else "$uCode:${first.subFlagCode}",
                                color = theme.warningColor,
                                fontSize = theme.scaledSp(11f),
                                fontFamily = theme.fontFlagCode
                            )
                        }
                    }
                }
            }

            corrections.take(10).forEach { c ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.inputBackground)
                        .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (c.scope == "UNIVERSAL") "Universal ${c.universalCode}" else "Subflag ${c.universalCode}:${c.subFlagCode}",
                            color = theme.accent,
                            fontSize = theme.scaledSp(11f),
                            fontFamily = theme.fontFlagCode,
                            fontWeight = FontWeight.Bold
                        )
                        Text(text = "→ ${c.assignedName}", color = theme.textPrimary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(12f))
                    }
                    IconButton(onClick = { onDeleteCorrection(c.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Remove override", tint = theme.errorColor, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var scope by remember { mutableStateOf(prefillScope) }
        var uniCode by remember { mutableStateOf(prefillUniCode) }
        var subCode by remember { mutableStateOf(prefillSubCode) }
        var name by remember { mutableStateOf("") }

        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val dlgTheme = LocalMetaTheme.current
            val chipColors = FilterChipDefaults.filterChipColors(
                containerColor = dlgTheme.inputBackground,
                labelColor = dlgTheme.textSecondary,
                selectedContainerColor = dlgTheme.accentContainer,
                selectedLabelColor = dlgTheme.accent
            )
            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                containerColor = dlgTheme.dialog,
                shape = RoundedCornerShape(dlgTheme.dialogRadius),
                title = {
                    Text(
                        "Add Manual Code Override",
                        color = dlgTheme.textPrimary,
                        fontFamily = dlgTheme.fontDialog,
                        fontSize = dlgTheme.scaledSp(16f),
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = scope == "UNIVERSAL",
                                onClick = { scope = "UNIVERSAL" },
                                label = { Text("Universal", fontFamily = dlgTheme.fontButton, fontSize = dlgTheme.scaledSp(12f)) },
                                colors = chipColors,
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = scope == "UNIVERSAL",
                                    borderColor = dlgTheme.border,
                                    selectedBorderColor = dlgTheme.accent
                                )
                            )
                            FilterChip(
                                selected = scope == "SUBFLAG",
                                onClick = { scope = "SUBFLAG" },
                                label = { Text("Subflag", fontFamily = dlgTheme.fontButton, fontSize = dlgTheme.scaledSp(12f)) },
                                colors = chipColors,
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = scope == "SUBFLAG",
                                    borderColor = dlgTheme.border,
                                    selectedBorderColor = dlgTheme.accent
                                )
                            )
                        }
                        OutlinedTextField(
                            value = uniCode,
                            onValueChange = { uniCode = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Universal Numeric Code") },
                            singleLine = true,
                            colors = dlgTheme.outlinedFieldColors(dlgTheme.inputBackground)
                        )
                        if (scope == "SUBFLAG") {
                            OutlinedTextField(
                                value = subCode,
                                onValueChange = { subCode = it.filter { ch -> ch.isDigit() } },
                                label = { Text("Subflag Numeric Code") },
                                singleLine = true,
                                colors = dlgTheme.outlinedFieldColors(dlgTheme.inputBackground)
                            )
                        }
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Readable Flag Name") },
                            singleLine = true,
                            colors = dlgTheme.outlinedFieldColors(dlgTheme.inputBackground)
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (uniCode.isNotBlank() && name.isNotBlank()) {
                                onAddOrUpdateCorrection(
                                    ManualCodeCorrection(
                                        scope = scope,
                                        universalCode = uniCode.trim(),
                                        subFlagCode = if (scope == "SUBFLAG") subCode.trim() else "",
                                        assignedName = name.trim()
                                    )
                                )
                                showAddDialog = false
                            }
                        },
                        colors = dlgTheme.primaryButtonColors(),
                        shape = RoundedCornerShape(dlgTheme.buttonRadius)
                    ) {
                        Text("Save Override", fontFamily = dlgTheme.fontButton, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddDialog = false }) {
                        Text("Cancel", color = dlgTheme.textSecondary, fontFamily = dlgTheme.fontButton)
                    }
                }
            )
        }
    }
}

@Composable
fun CodeToNameBatchQueueCard(
    queue: List<BatchConversionItem>,
    isBatchRunning: Boolean,
    isPaused: Boolean,
    onAddFiles: () -> Unit,
    onStartBatch: (retryFailedOnly: Boolean) -> Unit,
    onPauseResume: () -> Unit,
    onCancelBatch: () -> Unit,
    onMoveItem: (index: Int, delta: Int) -> Unit,
    onRemoveItem: (id: String) -> Unit,
    onExportItemResult: (BatchConversionItem) -> Unit,
    onExportSummary: () -> Unit
) {
    val theme = LocalMetaTheme.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
            .testTag("c2n_batch_queue_card"),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
        shape = RoundedCornerShape(theme.cardRadius)
    ) {
        Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "BATCH CONVERSION QUEUE (${queue.size} FILES)",
                    color = theme.textTertiary,
                    fontFamily = theme.fontCategoryHeader,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (queue.any { it.status == BatchItemStatus.COMPLETED || it.status == BatchItemStatus.FAILED }) {
                        Text(
                            text = "Summary",
                            color = theme.infoColor,
                            fontFamily = theme.fontButton,
                            fontSize = theme.scaledSp(11.5f),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clickable(onClick = onExportSummary)
                                .testTag("c2n_batch_export_summary")
                        )
                    }
                    Text(
                        text = "+ Add Files",
                        color = theme.accent,
                        fontFamily = theme.fontButton,
                        fontSize = theme.scaledSp(11.5f),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clickable(onClick = onAddFiles)
                            .testTag("c2n_batch_add_files")
                    )
                }
            }

            if (isBatchRunning) {
                val done = queue.count { it.status == BatchItemStatus.COMPLETED || it.status == BatchItemStatus.FAILED }
                val current = queue.firstOrNull { it.status == BatchItemStatus.RUNNING }?.fileName ?: "Preparing..."
                BatchProgressBanner(
                    title = "Converting Batch Files",
                    processedCount = done,
                    totalCount = queue.size,
                    currentLabel = current,
                    isPaused = isPaused,
                    onPauseResume = onPauseResume,
                    onCancel = onCancelBatch,
                    testTag = "c2n_batch_progress"
                )
            }

            if (queue.isEmpty()) {
                Text(
                    text = "Select multiple .json files at once to queue, reorder, convert, verify, and export in batch.",
                    color = theme.textSecondary,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(11.5f)
                )
            } else {
                queue.forEachIndexed { idx, item ->
                    val statusColor = when (item.status) {
                        BatchItemStatus.COMPLETED -> theme.accent
                        BatchItemStatus.FAILED -> theme.errorColor
                        BatchItemStatus.RUNNING -> theme.infoColor
                        BatchItemStatus.CANCELLED -> theme.warningColor
                        else -> theme.textSecondary
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.inputBackground)
                            .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${idx + 1}. ${item.fileName}",
                                color = theme.textPrimary,
                                fontFamily = theme.fontBody,
                                fontSize = theme.scaledSp(12f),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.status.label} • ${MetaToolsSharedUtils.formatBytes(item.byteSize)}" +
                                    (item.result?.let { " • ${String.format(Locale.US, "%.0f%%", it.baseResult.stats.mappingCoveragePercentage)} mapped" } ?: "") +
                                    (item.errorMessage?.let { " • $it" } ?: ""),
                                color = statusColor,
                                fontFamily = theme.fontBody,
                                fontSize = theme.scaledSp(10.5f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!isBatchRunning) {
                            IconButton(onClick = { onMoveItem(idx, -1) }, enabled = idx > 0, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", tint = theme.textSecondary, modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { onMoveItem(idx, 1) }, enabled = idx < queue.lastIndex, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", tint = theme.textSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                        if (item.result != null) {
                            IconButton(onClick = { onExportItemResult(item) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Download, contentDescription = "Save converted", tint = theme.accent, modifier = Modifier.size(16.dp))
                            }
                        }
                        IconButton(onClick = { onRemoveItem(item.id) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove queued file", tint = theme.errorColor, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onStartBatch(false) },
                        enabled = !isBatchRunning && queue.isNotEmpty(),
                        colors = theme.primaryButtonColors(),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("c2n_run_batch")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Convert All (${queue.size})", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(12f))
                    }
                    if (queue.any { it.status == BatchItemStatus.FAILED || it.status == BatchItemStatus.CANCELLED }) {
                        OutlinedButton(
                            onClick = { onStartBatch(true) },
                            enabled = !isBatchRunning,
                            border = androidx.compose.foundation.BorderStroke(1.dp, theme.border),
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier
                                .weight(0.8f)
                                .heightIn(min = 48.dp)
                                .testTag("c2n_retry_failed")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = theme.warningColor)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Retry Failed", color = theme.warningColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(12f))
                        }
                    }
                }
            }
        }
    }
}
