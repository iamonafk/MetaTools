package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MappingCompareEngine
import com.example.model.MultiFileComparisonReport
import com.example.model.SessionDiffReport
import com.example.ui.theme.LocalMetaTheme

private enum class MultiMatrixFilter(val label: String) {
    ALL("All Flags"),
    ONLY_ONE("Only In 1 File"),
    COMMON_ALL("Shared In All"),
    CODE_DIVERGENT("Code Changed")
}

@Composable
fun MultiFileMatrixSection(
    multiReport: MultiFileComparisonReport,
    searchQuery: String,
    onCopy: (String, String) -> Unit,
    onExportMatrix: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    var matrixFilter by remember { mutableStateOf(MultiMatrixFilter.ALL) }
    var visibleLimit by remember(matrixFilter, searchQuery) { mutableIntStateOf(60) }

    val totalSources = multiReport.sourceNames.size
    val filteredEntries = remember(multiReport, matrixFilter, searchQuery) {
        multiReport.entries.filter { entry ->
            val matchesMode = when (matrixFilter) {
                MultiMatrixFilter.ALL -> true
                MultiMatrixFilter.ONLY_ONE -> entry.presentInSourceLabels.size == 1
                MultiMatrixFilter.COMMON_ALL -> entry.presentInSourceLabels.size == totalSources
                MultiMatrixFilter.CODE_DIVERGENT -> entry.distinctCodesCount > 1
            }
            if (!matchesMode) return@filter false

            if (searchQuery.isBlank()) {
                true
            } else {
                MappingCompareEngine.matchesQuery(
                    searchQuery,
                    entry.flagName,
                    entry.category,
                    entry.namespacePrefix
                ) || entry.codesBySource.values.any { code ->
                    code != null && MappingCompareEngine.matchesQuery(searchQuery, code)
                } || entry.subFlagNames.any { sf ->
                    MappingCompareEngine.matchesQuery(searchQuery, sf)
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("multi_file_matrix_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Matrix Overview Header Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(theme.cardRadius))
                .background(theme.cardContainerColor())
                .border(theme.cardBorderWidth, theme.accentBorder, RoundedCornerShape(theme.cardRadius))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MULTI-FILE MATRIX (${totalSources} MAPPINGS)",
                    color = theme.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(theme.accentContainer)
                        .clickable(onClick = onExportMatrix)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, tint = theme.accent, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Export Matrix", color = theme.accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MatrixStatBox("Unique", "${multiReport.uniqueFlagsTotal}", theme.textPrimary, Modifier.weight(1f))
                MatrixStatBox("In All", "${multiReport.commonInAllCount}", theme.successColor, Modifier.weight(1f))
                MatrixStatBox("1-File", "${multiReport.onlyInOneFileCount}", theme.infoColor, Modifier.weight(1f))
                MatrixStatBox("Code Diff", "${multiReport.codeDivergentCount}", theme.updatedColor, Modifier.weight(1f))
            }

            if (multiReport.pairwiseDeltas.isNotEmpty()) {
                HorizontalDivider(color = theme.divider)
                Text("PAIRWISE DELTAS:", color = theme.textTertiary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                multiReport.pairwiseDeltas.forEach { delta ->
                    Text(
                        text = "• $delta",
                        color = theme.textSecondary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        // Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MultiMatrixFilter.entries.forEach { mf ->
                val selected = matrixFilter == mf
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (selected) theme.accentContainer else theme.cardContainerColor())
                        .border(1.dp, if (selected) theme.accent else theme.border, RoundedCornerShape(6.dp))
                        .clickable { matrixFilter = mf }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = mf.label,
                        color = if (selected) theme.accent else theme.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Text(
            text = "Showing ${minOf(visibleLimit, filteredEntries.size)} of ${filteredEntries.size} cross-file entries",
            color = theme.textTertiary,
            fontSize = 11.sp
        )

        filteredEntries.take(visibleLimit).forEach { entry ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(theme.cardContainerColor())
                    .border(
                        1.dp,
                        if (entry.distinctCodesCount > 1) theme.updatedColor.copy(alpha = 0.5f) else theme.border,
                        RoundedCornerShape(10.dp)
                    )
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onCopy(entry.flagName, "Flag Name") },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = entry.flagName,
                            color = theme.textPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy flag name",
                            tint = theme.textTertiary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${entry.presentInSourceLabels.size}/$totalSources files",
                        color = if (entry.presentInSourceLabels.size == totalSources) theme.successColor else theme.infoColor,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Text(
                    text = "${entry.category} • ${entry.namespacePrefix}",
                    color = theme.textTertiary,
                    fontSize = 10.sp
                )

                HorizontalDivider(color = theme.divider)

                multiReport.sourceNames.forEach { srcName ->
                    val code = entry.codesBySource[srcName]
                    val subs = entry.subflagCountsBySource[srcName] ?: 0
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = srcName,
                            color = theme.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (code != null) "$code ($subs subs)" else "Missing",
                            color = if (code != null) theme.successColor else theme.errorColor.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        if (filteredEntries.size > visibleLimit) {
            OutlinedButton(
                onClick = { visibleLimit += 80 },
                border = BorderStroke(1.dp, theme.border),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Load More (${filteredEntries.size - visibleLimit} remaining)",
                    color = theme.accent,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun SessionDiffSummaryCard(
    sessionDiff: SessionDiffReport,
    onInspectFlagByName: (String) -> Unit,
    onCopy: (String, String) -> Unit
) {
    val theme = LocalMetaTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(theme.cardRadius))
            .background(theme.cardContainerColor())
            .border(theme.cardBorderWidth, theme.infoColor.copy(alpha = 0.5f), RoundedCornerShape(theme.cardRadius))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "SAVED SESSION COMPARISON DIFF",
            color = theme.infoColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "A: ${sessionDiff.sessionALabel}\nB: ${sessionDiff.sessionBLabel}",
            color = theme.textPrimary,
            fontSize = 11.5.sp,
            fontFamily = FontFamily.Monospace
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MatrixStatBox(
                "Δ New",
                "${if (sessionDiff.deltaNewCount >= 0) "+" else ""}${sessionDiff.deltaNewCount}",
                theme.successColor,
                Modifier.weight(1f)
            )
            MatrixStatBox(
                "Δ Removed",
                "${if (sessionDiff.deltaRemovedCount >= 0) "+" else ""}${sessionDiff.deltaRemovedCount}",
                theme.errorColor,
                Modifier.weight(1f)
            )
            MatrixStatBox(
                "Δ Updated",
                "${if (sessionDiff.deltaUpdatedCount >= 0) "+" else ""}${sessionDiff.deltaUpdatedCount}",
                theme.updatedColor,
                Modifier.weight(1f)
            )
            MatrixStatBox(
                "Shifts",
                "${sessionDiff.statusTransitions.size}",
                theme.warningColor,
                Modifier.weight(1f)
            )
        }

        if (sessionDiff.newlyAppearedInB.isNotEmpty()) {
            Text(
                text = "NEWLY APPEARED IN SESSION B (${sessionDiff.newlyAppearedInB.size}):",
                color = theme.successColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
            sessionDiff.newlyAppearedInB.take(15).forEach { flag ->
                Text(
                    text = "+ $flag",
                    color = theme.textPrimary,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onInspectFlagByName(flag) }
                        .padding(vertical = 2.dp)
                )
            }
        }

        if (sessionDiff.statusTransitions.isNotEmpty()) {
            Text(
                text = "STATUS TRANSITIONS A → B (${sessionDiff.statusTransitions.size}):",
                color = theme.warningColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
            sessionDiff.statusTransitions.take(15).forEach { tr ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCopy(tr.flagName, "Transition Flag") }
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = tr.flagName,
                        color = theme.textPrimary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${tr.statusInA} → ${tr.statusInB}",
                        color = theme.updatedColor,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

@Composable
private fun MatrixStatBox(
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
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = value, color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        Text(text = label, color = theme.textTertiary, fontSize = 9.5.sp, maxLines = 1)
    }
}
