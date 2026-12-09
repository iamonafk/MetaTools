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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.theme.ThemeColorMath
import com.example.model.CategoryValidationResult
import com.example.model.CompareSource
import com.example.model.ComparisonReport
import com.example.model.CustomRuleType
import com.example.model.CustomValidationRule
import com.example.model.ExportFileFormat
import com.example.model.FlagActivityHistoryItem
import com.example.model.FrequentlyModifiedFlagItem
import com.example.model.GrowthForecastReport
import com.example.model.MappingGovernanceAuditReport
import com.example.model.MappingSnapshotRecord
import com.example.model.StructuralConflictItem
import com.example.model.ThreeWayComparisonReport
import com.example.ui.theme.LocalMetaTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MappingThreeWaySetupAndResultsCard(
    baseSource: CompareSource,
    sourceA: CompareSource?,
    sourceB: CompareSource?,
    availableSources: List<CompareSource>,
    isComparing: Boolean,
    threeWayReport: ThreeWayComparisonReport?,
    onSelectSource: (slotIndex: Int, CompareSource) -> Unit, // 0=Base, 1=A, 2=B
    onPickStorageFile: (slotIndex: Int) -> Unit,
    onOpenPasteDialog: (slotIndex: Int) -> Unit,
    onRunThreeWayCompare: () -> Unit,
    onOpenFlagDetailByName: (String) -> Unit
) {
    val theme = LocalMetaTheme.current
    var statusFilter by remember { mutableStateOf("ALL") }
    var visibleLimit by remember(threeWayReport, statusFilter) { mutableIntStateOf(60) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ThreeWaySlotPicker(
            slotLabel = "Base Mapping (Ancestor)",
            selected = baseSource,
            availableSources = availableSources,
            onSelect = { onSelectSource(0, it) },
            onPickFile = { onPickStorageFile(0) },
            onPaste = { onOpenPasteDialog(0) },
            testTag = "three_way_base"
        )
        ThreeWaySlotPicker(
            slotLabel = "Branch A Mapping",
            selected = sourceA,
            availableSources = availableSources,
            onSelect = { onSelectSource(1, it) },
            onPickFile = { onPickStorageFile(1) },
            onPaste = { onOpenPasteDialog(1) },
            testTag = "three_way_a"
        )
        ThreeWaySlotPicker(
            slotLabel = "Branch B Mapping",
            selected = sourceB,
            availableSources = availableSources,
            onSelect = { onSelectSource(2, it) },
            onPickFile = { onPickStorageFile(2) },
            onPaste = { onOpenPasteDialog(2) },
            testTag = "three_way_b"
        )

        Button(
            onClick = onRunThreeWayCompare,
            enabled = !isComparing && sourceA != null && sourceB != null,
            colors = theme.primaryButtonColors(),
            shape = RoundedCornerShape(theme.buttonRadius),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("button_run_three_way")
        ) {
            if (isComparing) {
                CircularProgressIndicator(color = theme.onAccent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Running 3-Way Merge Diff...", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(13f))
            } else {
                Icon(Icons.Default.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Run 3-Way Comparison", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(13.5f))
            }
        }

        if (threeWayReport != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                    .testTag("three_way_report_card"),
                colors = CardDefaults.cardColors(containerColor = theme.background),
                shape = RoundedCornerShape(theme.cardRadius)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "3-Way Matrix: ${threeWayReport.totalUniqueFlags} unique flags",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(13f),
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val chips = listOf(
                            Triple("ALL", "All (${threeWayReport.totalUniqueFlags})", theme.textPrimary),
                            Triple("CONFLICT_A_B", "Conflicts (${threeWayReport.conflictBetweenAAndB})", theme.errorColor),
                            Triple("ONLY_IN_A", "A Only (${threeWayReport.addedInAOnly})", theme.infoColor),
                            Triple("ONLY_IN_B", "B Only (${threeWayReport.addedInBOnly})", theme.successColor),
                            Triple("UPDATED_AGREE", "Agree (${threeWayReport.addedInBothAgree})", theme.warningColor),
                            Triple("REMOVED_IN_BOTH", "Removed (${threeWayReport.removedFromBase})", theme.errorColor)
                        )
                        chips.forEach { (key, label, color) ->
                            val selected = statusFilter == key
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (selected) color.copy(alpha = 0.16f) else theme.cardContainerColor())
                                    .border(1.dp, if (selected) color else theme.border, RoundedCornerShape(6.dp))
                                    .clickable { statusFilter = key }
                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) color else theme.textSecondary,
                                    fontSize = theme.scaledSp(11f),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    val filtered = remember(threeWayReport, statusFilter) {
                        if (statusFilter == "ALL") threeWayReport.entries
                        else threeWayReport.entries.filter { it.resolutionStatus == statusFilter }
                    }
                    filtered.take(visibleLimit).forEach { entry ->
                        val statusColor = when (entry.resolutionStatus) {
                            "CONFLICT_A_B" -> theme.errorColor
                            "ONLY_IN_A" -> theme.infoColor
                            "ONLY_IN_B" -> theme.successColor
                            "UPDATED_AGREE" -> theme.warningColor
                            "REMOVED_IN_BOTH" -> theme.errorColor
                            else -> theme.textTertiary
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(theme.cardContainerColor())
                                .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                                .clickable { onOpenFlagDetailByName(entry.flagName) }
                                .padding(9.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = entry.flagName,
                                    color = theme.textPrimary,
                                    fontFamily = theme.fontFlagName,
                                    fontSize = theme.scaledSp(12f),
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = entry.resolutionStatus,
                                    color = statusColor,
                                    fontSize = theme.scaledSp(10f),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "Base: ${entry.baseCode ?: "-"} (${entry.baseSubCount}s)  |  A: ${entry.sourceACode ?: "-"} (${entry.sourceASubCount}s)  |  B: ${entry.sourceBCode ?: "-"} (${entry.sourceBSubCount}s)",
                                color = theme.textSecondary,
                                fontSize = theme.scaledSp(10.5f),
                                fontFamily = theme.fontFlagCode
                            )
                        }
                    }
                    if (filtered.size > visibleLimit) {
                        TextButton(
                            onClick = { visibleLimit += 80 },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text("Show More (${filtered.size - visibleLimit} remaining)", color = theme.accent, fontSize = theme.scaledSp(12f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThreeWaySlotPicker(
    slotLabel: String,
    selected: CompareSource?,
    availableSources: List<CompareSource>,
    onSelect: (CompareSource) -> Unit,
    onPickFile: () -> Unit,
    onPaste: () -> Unit,
    testTag: String
) {
    val theme = LocalMetaTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(theme.cardRadius))
            .background(theme.background)
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
            .padding(10.dp)
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(slotLabel, color = theme.textTertiary, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.SemiBold)
        Text(
            text = selected?.getLabel() ?: "Not selected",
            color = if (selected != null) theme.accent else theme.textSecondary,
            fontSize = theme.scaledSp(12f),
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            availableSources.forEach { src ->
                val isSel = selected == src
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isSel) theme.accentContainer else theme.cardContainerColor())
                        .border(1.dp, if (isSel) theme.accent else theme.border, RoundedCornerShape(6.dp))
                        .clickable { onSelect(src) }
                        .padding(horizontal = 9.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (src is CompareSource.BuiltIn) "Built-in" else "Active Custom",
                        color = if (isSel) theme.accent else theme.textPrimary,
                        fontSize = theme.scaledSp(11f),
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(theme.cardContainerColor())
                    .border(1.dp, theme.border, RoundedCornerShape(6.dp))
                    .clickable(onClick = onPickFile)
                    .padding(horizontal = 9.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Default.FolderOpen, contentDescription = "Pick JSON file", tint = theme.infoColor, modifier = Modifier.size(14.dp))
                    Text("File", color = theme.textPrimary, fontSize = theme.scaledSp(11f))
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(theme.cardContainerColor())
                    .border(1.dp, theme.border, RoundedCornerShape(6.dp))
                    .clickable(onClick = onPaste)
                    .padding(horizontal = 9.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Default.ContentPaste, contentDescription = "Paste JSON", tint = theme.warningColor, modifier = Modifier.size(14.dp))
                    Text("Paste", color = theme.textPrimary, fontSize = theme.scaledSp(11f))
                }
            }
        }
    }
}

@Composable
fun MappingGovernanceAuditSection(
    audit: MappingGovernanceAuditReport,
    onOpenFlagDetailByName: (String) -> Unit,
    onCopy: (String, String) -> Unit
) {
    val theme = LocalMetaTheme.current
    var conflictTab by remember { mutableIntStateOf(0) } // 0=Conflicts, 1=Structural, 2=Namespaces, 3=Classification & Migrations

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mapping_governance_audit_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // #6 Automatic Version Identification + #31 Integrity + #32 Consistency Scores
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
            shape = RoundedCornerShape(theme.cardRadius)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("GOVERNANCE, INTEGRITY & VERSION IDENTITY", color = theme.accent, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ScoreMeterPill("Integrity Score", audit.integrityScore, Modifier.weight(1f))
                    ScoreMeterPill("Consistency Score", audit.consistencyScore, Modifier.weight(1f))
                }
                Text(
                    text = "Parent Validation: ${audit.parentValidationPassedCount} valid • ${audit.parentValidationFailedCount} issues detected",
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(11.5f)
                )
                HorizontalDivider(color = theme.divider)
                VersionIdentityRow("Old", audit.oldVersionIdentity.sourceName, audit.oldVersionIdentity.detectedAppVersion, audit.oldVersionIdentity.detectedReleaseTag, audit.oldVersionIdentity.fingerprintHash)
                VersionIdentityRow("New", audit.newVersionIdentity.sourceName, audit.newVersionIdentity.detectedAppVersion, audit.newVersionIdentity.detectedReleaseTag, audit.newVersionIdentity.fingerprintHash)
            }
        }

        // Sub-navigation Tabs for Governance Audit
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val totalConflicts = audit.universalCodeConflicts.size + audit.subFlagCodeConflicts.size + audit.crossCategoryDuplicates.size + audit.duplicateNamespaceIssues.size
            val totalStructural = audit.orphanedSubFlags.size + audit.missingCodeIssues.size + audit.invalidCharIssues.size
            val tabs = listOf(
                "Code Conflicts ($totalConflicts)",
                "Orphans & Invalid ($totalStructural)",
                "Namespaces (${audit.namespaceConsistency.size})",
                "Confidence & Migrations (${audit.unclassifiedSuggestions.size + audit.categoryMigrations.size})"
            )
            tabs.forEachIndexed { idx, label ->
                FilterChip(
                    selected = conflictTab == idx,
                    onClick = { conflictTab = idx },
                    label = { Text(label, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f), maxLines = 1, softWrap = false) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = theme.cardContainerColor(),
                        labelColor = theme.textSecondary,
                        selectedContainerColor = theme.accentContainer,
                        selectedLabelColor = theme.accent
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = conflictTab == idx,
                        borderColor = theme.border,
                        selectedBorderColor = theme.accentBorder
                    )
                )
            }
        }

        when (conflictTab) {
            0 -> {
                ConflictBucketCard("Universal Code Conflicts (#7)", audit.universalCodeConflicts, theme.errorColor, onOpenFlagDetailByName)
                ConflictBucketCard("Subflag Code Conflicts (#8)", audit.subFlagCodeConflicts, theme.updatedColor, onOpenFlagDetailByName)
                ConflictBucketCard("Cross-Category Stem Duplicates (#9)", audit.crossCategoryDuplicates, theme.warningColor, onOpenFlagDetailByName)
                ConflictBucketCard("Duplicate Namespace Stems (#10)", audit.duplicateNamespaceIssues, theme.infoColor, onOpenFlagDetailByName)
            }
            1 -> {
                ConflictBucketCard("Orphaned & Reparented Subflags (#11)", audit.orphanedSubFlags, theme.errorColor, onOpenFlagDetailByName)
                ConflictBucketCard("Missing / Non-Numeric Codes (#13-#14)", audit.missingCodeIssues, theme.updatedColor, onOpenFlagDetailByName)
                ConflictBucketCard("Invalid Naming Characters (#15)", audit.invalidCharIssues, theme.warningColor, onOpenFlagDetailByName)
            }
            2 -> {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
                    colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
                    shape = RoundedCornerShape(theme.cardRadius)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("NAMESPACE PREFIX CONSISTENCY (#16 & #17)", color = theme.infoColor, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                        audit.namespaceConsistency.take(30).forEach { ns ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(theme.background)
                                    .padding(9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${ns.namespace} (${ns.totalFlags} flags)", color = theme.textPrimary, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.SemiBold, fontFamily = theme.fontFlagCode)
                                    Text("Snake-case: ${ns.snakeCaseCount} | Mixed: ${ns.camelOrMixedCount} | Dominant: ${ns.dominantCategory}", color = theme.textSecondary, fontSize = theme.scaledSp(10.5f))
                                }
                                Text(
                                    text = "${ns.consistencyPercent}%",
                                    color = if (ns.consistencyPercent >= 85) theme.successColor else theme.warningColor,
                                    fontSize = theme.scaledSp(12f),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
            3 -> {
                // #18 Category Confidence
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
                    colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
                    shape = RoundedCornerShape(theme.cardRadius)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("CATEGORY CLASSIFICATION CONFIDENCE (#18)", color = theme.accent, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                        audit.categoryConfidence.take(20).forEach { c ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${c.category} (${c.totalFlags})", color = theme.textPrimary, fontSize = theme.scaledSp(11.5f), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("H:${c.highCount} M:${c.mediumCount} L:${c.lowCount} • ${c.averageConfidenceScore}%", color = theme.textSecondary, fontSize = theme.scaledSp(11f), fontFamily = theme.fontFlagCode)
                            }
                        }
                    }
                }
                // #19 Unclassified Flag Suggestions
                if (audit.unclassifiedSuggestions.isNotEmpty()) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
                        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
                        shape = RoundedCornerShape(theme.cardRadius)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("UNCLASSIFIED CATEGORY SUGGESTIONS (#19)", color = theme.warningColor, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                                IconButton(
                                    onClick = {
                                        val txt = audit.unclassifiedSuggestions.joinToString("\n") { "${it.flagName} (${it.flagCode}) -> ${it.suggestedCategory} [${it.confidenceScore}%]" }
                                        onCopy(txt, "Unclassified Suggestions")
                                    }
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy unclassified suggestions", tint = theme.accent, modifier = Modifier.size(16.dp))
                                }
                            }
                            audit.unclassifiedSuggestions.take(30).forEach { s ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(theme.background)
                                        .clickable { onOpenFlagDetailByName(s.flagName) }
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${s.flagName} (${s.flagCode})", color = theme.textPrimary, fontSize = theme.scaledSp(11.5f), fontFamily = theme.fontFlagCode)
                                        Text("${s.reason} -> ${s.suggestedCategory}", color = theme.warningColor, fontSize = theme.scaledSp(10.5f))
                                    }
                                    Text("${s.confidenceScore}%", color = theme.successColor, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                // #20 Category Migrations
                if (audit.categoryMigrations.isNotEmpty()) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
                        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
                        shape = RoundedCornerShape(theme.cardRadius)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("CATEGORY MIGRATIONS (#20)", color = theme.infoColor, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                            audit.categoryMigrations.take(30).forEach { m ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(theme.background)
                                        .padding(8.dp)
                                ) {
                                    Text(m.flagName, color = theme.textPrimary, fontFamily = theme.fontFlagName, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.SemiBold)
                                    Text("${m.oldCategory} → ${m.newCategory}", color = theme.infoColor, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                                    Text(m.migrationReason, color = theme.textSecondary, fontSize = theme.scaledSp(10.5f))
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
private fun ScoreMeterPill(title: String, score: Int, modifier: Modifier = Modifier) {
    val theme = LocalMetaTheme.current
    val color = when {
        score >= 85 -> theme.successColor
        score >= 60 -> theme.warningColor
        else -> theme.errorColor
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(theme.background)
            .border(1.dp, theme.border, RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, color = theme.textSecondary, fontSize = theme.scaledSp(11f))
            Text("$score%", color = color, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(
            progress = { (score / 100f).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
            color = color,
            trackColor = theme.progressTrack
        )
    }
}

@Composable
private fun VersionIdentityRow(
    side: String,
    sourceName: String,
    version: String?,
    tag: String?,
    hash: String
) {
    val theme = LocalMetaTheme.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text("$side: $sourceName", color = theme.textPrimary, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = "App Ver: ${version ?: "Unknown"} • Tag: ${tag ?: "None"}",
                color = theme.textSecondary,
                fontSize = theme.scaledSp(10.5f)
            )
        }
        Text("#$hash", color = theme.infoColor, fontSize = theme.scaledSp(10.5f), fontFamily = theme.fontFlagCode)
    }
}

@Composable
private fun ConflictBucketCard(
    title: String,
    items: List<StructuralConflictItem>,
    accent: Color,
    onOpenFlagDetailByName: (String) -> Unit
) {
    val theme = LocalMetaTheme.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
        shape = RoundedCornerShape(theme.cardRadius)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(title, color = accent, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.Bold)
                Text("${items.size}", color = if (items.isEmpty()) theme.successColor else accent, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.Bold)
            }
            if (items.isEmpty()) {
                Text("No issues detected in this check.", color = theme.textTertiary, fontSize = theme.scaledSp(11.5f))
            } else {
                items.take(25).forEach { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.background)
                            .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                            .clickable {
                                val firstFlag = item.flagName.substringBefore(",").substringBefore(" ").trim()
                                if (firstFlag.isNotBlank()) onOpenFlagDetailByName(firstFlag)
                            }
                            .padding(8.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${item.flagName} (${item.flagCode})", color = theme.textPrimary, fontFamily = theme.fontFlagName, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(item.severity, color = accent, fontSize = theme.scaledSp(10f), fontWeight = FontWeight.Bold)
                        }
                        Text(item.description, color = theme.textSecondary, fontSize = theme.scaledSp(10.5f))
                    }
                }
            }
        }
    }
}

@Composable
fun MappingGraphsAndTrendsSection(
    audit: MappingGovernanceAuditReport,
    forecast: GrowthForecastReport?,
    frequentlyModified: List<FrequentlyModifiedFlagItem>,
    flagActivityTimeline: List<FlagActivityHistoryItem>,
    activitySearchQuery: String,
    onActivitySearchQueryChange: (String) -> Unit,
    onOpenFlagDetailByName: (String) -> Unit
) {
    val theme = LocalMetaTheme.current
    var graphMode by remember { mutableIntStateOf(0) } // 0=Universal, 1=Subflag, 2=Category Matrix

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mapping_graphs_trends_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // #28 & #29 Category Balance & Largest Categories
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
            shape = RoundedCornerShape(theme.cardRadius)
        ) {
            Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("CATEGORY BALANCE & LARGEST CATEGORIES (#28 & #29)", color = theme.accent, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                val bal = audit.categoryBalance
                Text(
                    text = "Balance Score: ${bal.balanceScore}% • Active: ${bal.activeCategoriesCount} • Empty: ${bal.emptyCategoriesCount} • Mean: ${"%.1f".format(bal.meanFlagsPerCategory)} • Median: ${bal.medianFlagsPerCategory}",
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(11.5f)
                )
                Text(
                    text = "Largest: ${bal.topCategoryName} (${bal.topCategoryCount} flags, ${"%.1f".format(bal.topCategorySharePercent)}%)",
                    color = theme.textPrimary,
                    fontSize = theme.scaledSp(12f),
                    fontWeight = FontWeight.SemiBold
                )
                val maxCat = maxOf(1, bal.largestCategories.maxOfOrNull { it.totalUniqueFlags } ?: 1)
                bal.largestCategories.take(8).forEach { c ->
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(c.categoryName, color = theme.textSecondary, fontSize = theme.scaledSp(11f), modifier = Modifier.width(120.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        LinearProgressIndicator(
                            progress = { c.totalUniqueFlags.toFloat() / maxCat.toFloat() },
                            modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = theme.progressActive,
                            trackColor = theme.progressTrack
                        )
                        Text("${c.totalUniqueFlags}", color = theme.textPrimary, fontSize = theme.scaledSp(11f), fontFamily = theme.fontFlagCode)
                    }
                }
            }
        }

        // #30 Growth Forecast
        if (forecast != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
                colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
                shape = RoundedCornerShape(theme.cardRadius)
            ) {
                Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.TrendingUp, contentDescription = null, tint = theme.infoColor, modifier = Modifier.size(16.dp))
                            Text("MAPPING GROWTH FORECAST (#30)", color = theme.infoColor, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                        }
                        Text(forecast.trendDirection, color = theme.accent, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "Based on ${forecast.basedOnSnapshotsCount} checkpoints • Avg Δ/Release: ${"%+.1f".format(forecast.avgDeltaFlagsPerRelease)} flags, ${"%+.1f".format(forecast.avgDeltaSubFlagsPerRelease)} subflags",
                        color = theme.textSecondary,
                        fontSize = theme.scaledSp(11.5f)
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        ForecastPill("Current", "${forecast.currentTotalFlags}", theme.textPrimary)
                        ForecastPill("+1 Release", "${forecast.projectedNext1Release}", theme.infoColor)
                        ForecastPill("+3 Releases", "${forecast.projectedNext3Releases}", theme.accent)
                        ForecastPill("+5 Releases", "${forecast.projectedNext5Releases}", theme.warningColor)
                    }
                }
            }
        }

        // #21, #22, #23 Relationship Graphs
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
            shape = RoundedCornerShape(theme.cardRadius)
        ) {
            Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("DEPENDENCY & RELATIONSHIP GRAPHS (#21-#23)", color = theme.accent, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val graphChipColors = FilterChipDefaults.filterChipColors(
                        containerColor = theme.background,
                        labelColor = theme.textSecondary,
                        selectedContainerColor = theme.accentContainer,
                        selectedLabelColor = theme.accent
                    )
                    FilterChip(
                        selected = graphMode == 0,
                        onClick = { graphMode = 0 },
                        label = { Text("Universal Edges (${audit.universalRelationships.size})", fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f)) },
                        colors = graphChipColors,
                        border = FilterChipDefaults.filterChipBorder(enabled = true, selected = graphMode == 0, borderColor = theme.border, selectedBorderColor = theme.accentBorder)
                    )
                    FilterChip(
                        selected = graphMode == 1,
                        onClick = { graphMode = 1 },
                        label = { Text("Subflag Graph (${audit.subFlagRelationships.size})", fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f)) },
                        colors = graphChipColors,
                        border = FilterChipDefaults.filterChipBorder(enabled = true, selected = graphMode == 1, borderColor = theme.border, selectedBorderColor = theme.accentBorder)
                    )
                    FilterChip(
                        selected = graphMode == 2,
                        onClick = { graphMode = 2 },
                        label = { Text("Category Matrix (${audit.categoryDependencies.size})", fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f)) },
                        colors = graphChipColors,
                        border = FilterChipDefaults.filterChipBorder(enabled = true, selected = graphMode == 2, borderColor = theme.border, selectedBorderColor = theme.accentBorder)
                    )
                }

                when (graphMode) {
                    0 -> {
                        if (audit.universalRelationships.isEmpty()) {
                            Text("No universal flag links found in current diff.", color = theme.textTertiary, fontSize = theme.scaledSp(11.5f))
                        } else {
                            audit.universalRelationships.take(25).forEach { edge ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(theme.background)
                                        .clickable { onOpenFlagDetailByName(edge.toFlag) }
                                        .padding(8.dp)
                                ) {
                                    Text("${edge.fromFlag}  ↔  ${edge.toFlag}", color = theme.textPrimary, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.SemiBold, fontFamily = theme.fontFlagCode)
                                    Text("${edge.relationshipType}: ${edge.label}", color = theme.infoColor, fontSize = theme.scaledSp(10.5f))
                                }
                            }
                        }
                    }
                    1 -> {
                        audit.subFlagRelationships.take(25).forEach { rel ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(theme.background)
                                    .padding(8.dp)
                            ) {
                                Text("Subflag: ${rel.subFlagName} (${rel.parentFlags.size} parents)", color = theme.accent, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.Bold, fontFamily = theme.fontFlagCode)
                                Text("Parents: ${rel.parentFlags.take(4).joinToString(", ")}", color = theme.textPrimary, fontSize = theme.scaledSp(11f))
                                Text("Categories: ${rel.parentCategories.joinToString(", ")} • Codes: ${rel.distinctCodes.joinToString(", ")}", color = theme.textSecondary, fontSize = theme.scaledSp(10.5f))
                            }
                        }
                    }
                    2 -> {
                        if (audit.categoryDependencies.isEmpty()) {
                            Text("No shared-subflag cross-category dependencies detected.", color = theme.textTertiary, fontSize = theme.scaledSp(11.5f))
                        } else {
                            audit.categoryDependencies.take(25).forEach { dep ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(theme.background)
                                        .padding(8.dp)
                                ) {
                                    Text("${dep.categoryA}  ↔  ${dep.categoryB} (${dep.sharedSubFlagsCount} shared subflags)", color = theme.textPrimary, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.SemiBold)
                                    Text("Tokens: ${dep.sampleSharedTokens.joinToString(", ")}", color = theme.textSecondary, fontSize = theme.scaledSp(10.5f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // #26 & #27 Historical Flag Activity & Frequently Modified Flags
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
            shape = RoundedCornerShape(theme.cardRadius)
        ) {
            Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("HISTORICAL ACTIVITY & FREQUENTLY MODIFIED FLAGS (#26 & #27)", color = theme.warningColor, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = activitySearchQuery,
                    onValueChange = onActivitySearchQueryChange,
                    singleLine = true,
                    placeholder = { Text("Enter exact flag name to trace history...", color = theme.textTertiary, fontSize = theme.scaledSp(12f)) },
                    colors = theme.outlinedFieldColors(theme.background),
                    modifier = Modifier.fillMaxWidth()
                )
                if (flagActivityTimeline.isNotEmpty()) {
                    val fmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.US) }
                    Text("Timeline for '${activitySearchQuery.trim()}':", color = theme.accent, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.SemiBold)
                    flagActivityTimeline.forEach { ev ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(theme.background)
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ev.snapshotLabel, color = theme.textPrimary, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Code: ${ev.code ?: "-"} • ${ev.subFlagCount} subflags", color = theme.textSecondary, fontSize = theme.scaledSp(10.5f))
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(ev.status, color = theme.warningColor, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                                Text(fmt.format(Date(ev.timestamp)), color = theme.textTertiary, fontSize = theme.scaledSp(10f))
                            }
                        }
                    }
                }
                if (frequentlyModified.isNotEmpty()) {
                    Text("Frequently Modified Across Sessions:", color = theme.textSecondary, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.SemiBold)
                    frequentlyModified.take(15).forEach { f ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(theme.background)
                                .clickable { onOpenFlagDetailByName(f.flagName) }
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(f.flagName, color = theme.textPrimary, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.SemiBold, fontFamily = theme.fontFlagCode)
                                Text("${f.category} • Latest: ${f.latestStatus}", color = theme.textSecondary, fontSize = theme.scaledSp(10.5f))
                            }
                            Text("${f.modificationCount}/${f.totalAppearances}x", color = theme.updatedColor, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Text("Run additional comparisons to populate cross-session modification trends.", color = theme.textTertiary, fontSize = theme.scaledSp(11f))
                }
            }
        }
    }
}

@Composable
private fun ForecastPill(label: String, value: String, color: Color) {
    val theme = LocalMetaTheme.current
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(theme.background)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, color = theme.textTertiary, fontSize = theme.scaledSp(10f))
        Text(value, color = color, fontSize = theme.scaledSp(13f), fontWeight = FontWeight.Bold, fontFamily = theme.fontFlagCode)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MappingSnapshotsAndRulesSection(
    report: ComparisonReport,
    audit: MappingGovernanceAuditReport,
    snapshots: List<MappingSnapshotRecord>,
    customRules: List<CustomValidationRule>,
    selectedCategories: Set<String>,
    selectedUniversalFlagsCount: Int,
    selectedSubFlagsCount: Int,
    activeCategoryName: String,
    bulkValidationResults: List<CategoryValidationResult>,
    onCreateSnapshot: (label: String) -> Unit,
    onRestoreSnapshot: (snapshotId: String) -> Unit,
    onDeleteSnapshot: (snapshotId: String) -> Unit,
    onAddCustomRule: (name: String, type: CustomRuleType, pattern: String, category: String) -> Unit,
    onToggleCustomRule: (ruleId: String) -> Unit,
    onDeleteCustomRule: (ruleId: String) -> Unit,
    onRunBulkCategoryValidation: () -> Unit,
    onExportSpecialized: (kind: String, format: ExportFileFormat, saveToFile: Boolean) -> Unit,
    onResetSavedFilterPreferences: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val infoArgb = theme.infoColor.toArgb().toLong() and 0xFFFFFFFFL
    val onInfo = Color(
        ThemeColorMath.ensureReadableForeground(
            if (ThemeColorMath.isLightColor(infoArgb)) 0xFF0F172AL else 0xFFFFFFFFL,
            infoArgb,
            4.5f
        )
    )
    var snapshotLabel by remember { mutableStateOf("") }
    var ruleName by remember { mutableStateOf("") }
    var rulePattern by remember { mutableStateOf("") }
    var ruleType by remember { mutableStateOf(CustomRuleType.REQUIRED_PREFIX) }
    var ruleCategory by remember { mutableStateOf("All Categories") }
    var exportFormat by remember { mutableStateOf(ExportFileFormat.JSON) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mapping_snapshots_rules_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // #3, #4, #5 Snapshot Timeline & Restoration
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
            shape = RoundedCornerShape(theme.cardRadius)
        ) {
            Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("MAPPING SNAPSHOTS & TIMELINE (#3-#5)", color = theme.accent, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = snapshotLabel,
                        onValueChange = { snapshotLabel = it },
                        singleLine = true,
                        colors = theme.outlinedFieldColors(theme.background),
                        placeholder = { Text("Snapshot label (e.g. v436.0)", color = theme.textTertiary, fontSize = theme.scaledSp(12f)) },
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            onCreateSnapshot(snapshotLabel.trim())
                            snapshotLabel = ""
                        },
                        colors = theme.primaryButtonColors(),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.height(theme.minTouchTarget)
                    ) {
                        Icon(Icons.Default.BookmarkAdd, contentDescription = "Save snapshot", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Save", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(12f))
                    }
                }
                if (snapshots.isEmpty()) {
                    Text("No snapshots saved yet.", color = theme.textTertiary, fontSize = theme.scaledSp(11.5f))
                } else {
                    val fmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.US) }
                    snapshots.take(10).forEach { snap ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(theme.background)
                                .padding(9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(snap.label, color = theme.textPrimary, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.Bold)
                                Text("${snap.totalFlags} flags • H:${snap.healthScore}% I:${snap.integrityScore}% C:${snap.consistencyScore}%", color = theme.textSecondary, fontSize = theme.scaledSp(10.5f))
                                Text("${fmt.format(Date(snap.timestamp))} • #${snap.fingerprintHash}", color = theme.textTertiary, fontSize = theme.scaledSp(10f), fontFamily = theme.fontFlagCode)
                            }
                            IconButton(onClick = { onRestoreSnapshot(snap.id) }) {
                                Icon(Icons.Default.Restore, contentDescription = "Restore snapshot ${snap.label}", tint = theme.accent)
                            }
                            IconButton(onClick = { onDeleteSnapshot(snap.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete snapshot ${snap.label}", tint = theme.errorColor)
                            }
                        }
                    }
                }
            }
        }

        // #33 Custom Validation Rules & Violations
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
            shape = RoundedCornerShape(theme.cardRadius)
        ) {
            Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Rule, contentDescription = null, tint = theme.infoColor, modifier = Modifier.size(16.dp))
                    Text("CUSTOM VALIDATION RULES (#33)", color = theme.infoColor, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                }
                OutlinedTextField(
                    value = ruleName,
                    onValueChange = { ruleName = it },
                    singleLine = true,
                    colors = theme.outlinedFieldColors(theme.background),
                    placeholder = { Text("Rule name (e.g. IG prefix check)", color = theme.textTertiary, fontSize = theme.scaledSp(12f)) },
                    modifier = Modifier.fillMaxWidth()
                )
                val ruleChipColors = FilterChipDefaults.filterChipColors(
                    containerColor = theme.background,
                    labelColor = theme.textSecondary,
                    selectedContainerColor = theme.accentContainer,
                    selectedLabelColor = theme.accent
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CustomRuleType.entries.forEach { rt ->
                        FilterChip(
                            selected = ruleType == rt,
                            onClick = { ruleType = rt },
                            label = { Text(rt.label, fontFamily = theme.fontButton, fontSize = theme.scaledSp(10.5f)) },
                            colors = ruleChipColors,
                            border = FilterChipDefaults.filterChipBorder(enabled = true, selected = ruleType == rt, borderColor = theme.border, selectedBorderColor = theme.accentBorder)
                        )
                    }
                }
                if (ruleType != CustomRuleType.NUMERIC_CODE_REQUIRED) {
                    OutlinedTextField(
                        value = rulePattern,
                        onValueChange = { rulePattern = it },
                        singleLine = true,
                        colors = theme.outlinedFieldColors(theme.background),
                        placeholder = { Text("Prefix / Substring / Regex / Number", color = theme.textTertiary, fontSize = theme.scaledSp(12f)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val catChoices = listOf("All Categories") + report.categoryAnalytics.filter { it.totalUniqueFlags > 0 }.map { it.categoryName }.take(10)
                    catChoices.forEach { c ->
                        FilterChip(
                            selected = ruleCategory == c,
                            onClick = { ruleCategory = c },
                            label = { Text(c, fontFamily = theme.fontButton, fontSize = theme.scaledSp(10.5f)) },
                            colors = ruleChipColors,
                            border = FilterChipDefaults.filterChipBorder(enabled = true, selected = ruleCategory == c, borderColor = theme.border, selectedBorderColor = theme.accentBorder)
                        )
                    }
                }
                Button(
                    onClick = {
                        if (ruleName.isNotBlank()) {
                            onAddCustomRule(ruleName.trim(), ruleType, rulePattern.trim(), ruleCategory)
                            ruleName = ""
                            rulePattern = ""
                        }
                    },
                    enabled = ruleName.isNotBlank() && (ruleType == CustomRuleType.NUMERIC_CODE_REQUIRED || rulePattern.isNotBlank()),
                    colors = ButtonDefaults.buttonColors(containerColor = theme.infoColor, contentColor = onInfo, disabledContainerColor = theme.cardHover, disabledContentColor = theme.textTertiary),
                    shape = RoundedCornerShape(theme.buttonRadius),
                    modifier = Modifier.fillMaxWidth().height(theme.minTouchTarget)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Validation Rule", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(12.5f))
                }

                customRules.forEach { rule ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.background)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rule.name, color = theme.textPrimary, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.SemiBold)
                            Text("${rule.type.label}: ${rule.patternOrValue.ifBlank { "Numeric" }} • ${rule.targetCategory}", color = theme.textSecondary, fontSize = theme.scaledSp(10.5f))
                        }
                        Switch(checked = rule.isEnabled, onCheckedChange = { onToggleCustomRule(rule.id) }, colors = theme.switchColors())
                        IconButton(onClick = { onDeleteCustomRule(rule.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete rule ${rule.name}", tint = theme.errorColor, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                if (audit.customRuleViolations.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = theme.errorColor, modifier = Modifier.size(15.dp))
                        Text("Violations (${audit.customRuleViolations.size})", color = theme.errorColor, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.Bold)
                    }
                    audit.customRuleViolations.take(20).forEach { v ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(theme.background)
                                .padding(8.dp)
                        ) {
                            Text("${v.flagName} (${v.flagCode})", color = theme.textPrimary, fontSize = theme.scaledSp(11.5f), fontFamily = theme.fontFlagCode)
                            Text(v.detail, color = theme.errorColor, fontSize = theme.scaledSp(10.5f))
                        }
                    }
                }
            }
        }

        // #34 Bulk Category Validation
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
            shape = RoundedCornerShape(theme.cardRadius)
        ) {
            Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("BULK CATEGORY VALIDATION (#34)", color = theme.accent, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                OutlinedButton(
                    onClick = onRunBulkCategoryValidation,
                    shape = RoundedCornerShape(theme.buttonRadius),
                    modifier = Modifier.fillMaxWidth().height(theme.minTouchTarget).border(1.dp, theme.accentBorder, RoundedCornerShape(theme.buttonRadius))
                ) {
                    Icon(Icons.Default.Verified, contentDescription = null, tint = theme.accent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (selectedCategories.isEmpty()) "Validate All Active Categories" else "Validate ${selectedCategories.size} Selected Categories",
                        color = theme.accent,
                        fontFamily = theme.fontButton,
                        fontWeight = FontWeight.Bold,
                        fontSize = theme.scaledSp(12.5f)
                    )
                }
                bulkValidationResults.take(25).forEach { r ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.background)
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(r.categoryName, color = theme.textPrimary, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.SemiBold)
                            Text("Valid: ${r.validFlags}/${r.totalFlags} • Conflicts: ${r.conflictsCount} • Rules: ${r.ruleViolationsCount}", color = theme.textSecondary, fontSize = theme.scaledSp(10.5f))
                        }
                        Text("${r.passRatePercent}%", color = if (r.passRatePercent >= 90) theme.successColor else theme.warningColor, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // #35-#39 Specialized Exports + #40 Preferences Reset
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
            shape = RoundedCornerShape(theme.cardRadius)
        ) {
            Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("SPECIALIZED EXPORTS & FILTER PREFERENCES (#35-#40)", color = theme.accent, fontFamily = theme.fontCategoryHeader, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                val fmtChipColors = FilterChipDefaults.filterChipColors(
                    containerColor = theme.background,
                    labelColor = theme.textSecondary,
                    selectedContainerColor = theme.accentContainer,
                    selectedLabelColor = theme.accent
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = exportFormat == ExportFileFormat.JSON,
                        onClick = { exportFormat = ExportFileFormat.JSON },
                        label = { Text("JSON Format", fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f)) },
                        colors = fmtChipColors,
                        border = FilterChipDefaults.filterChipBorder(enabled = true, selected = exportFormat == ExportFileFormat.JSON, borderColor = theme.border, selectedBorderColor = theme.accentBorder)
                    )
                    FilterChip(
                        selected = exportFormat == ExportFileFormat.TXT,
                        onClick = { exportFormat = ExportFileFormat.TXT },
                        label = { Text("TXT Format", fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f)) },
                        colors = fmtChipColors,
                        border = FilterChipDefaults.filterChipBorder(enabled = true, selected = exportFormat == ExportFileFormat.TXT, borderColor = theme.border, selectedBorderColor = theme.accentBorder)
                    )
                }

                val exportItems = listOf(
                    Triple("MULTI_CATEGORY", "Multi-Category Export (${if (selectedCategories.isEmpty()) "All" else "${selectedCategories.size} cats"})", true),
                    Triple("SELECTED_UNIVERSAL", "Selected Universal Flags ($selectedUniversalFlagsCount selected)", selectedUniversalFlagsCount > 0),
                    Triple("SELECTED_SUBFLAGS", "Selected Subflags ($selectedSubFlagsCount selected)", selectedSubFlagsCount > 0),
                    Triple("CATEGORY_COMPARE", "Category Comparison (${activeCategoryName})", true),
                    Triple("FULL_GOVERNANCE", "Full Governance & Audit Report", true)
                )
                exportItems.forEach { (kind, label, enabled) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.background)
                            .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            color = if (enabled) theme.textPrimary else theme.textTertiary,
                            fontSize = theme.scaledSp(11.5f),
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(onClick = { onExportSpecialized(kind, exportFormat, true) }, enabled = enabled) {
                            Icon(Icons.Default.Download, contentDescription = "Save $label", tint = if (enabled) theme.accent else theme.textTertiary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onExportSpecialized(kind, exportFormat, false) }, enabled = enabled) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy $label", tint = if (enabled) theme.infoColor else theme.textTertiary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onExportSpecialized("SHARE_$kind", exportFormat, false) }, enabled = enabled) {
                            Icon(Icons.Default.Share, contentDescription = "Share $label", tint = if (enabled) theme.textPrimary else theme.textTertiary, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                TextButton(
                    onClick = onResetSavedFilterPreferences,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Reset Saved Compare Filter Preferences (#40)", color = theme.textSecondary, fontSize = theme.scaledSp(11.5f))
                }
            }
        }
    }
}
