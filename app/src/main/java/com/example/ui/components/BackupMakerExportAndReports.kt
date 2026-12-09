package com.example.ui.components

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.theme.ThemeColorMath
import com.example.model.BackupExportScope
import com.example.model.BackupMakerExportFormat
import com.example.model.BackupMakerExportHistoryEntry
import com.example.model.MakerValidationReport
import com.example.model.MakerValidationSeverity
import com.example.ui.theme.LocalMetaTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BackupMakerPreviewSection(
    selectedFormat: BackupMakerExportFormat,
    selectedScope: BackupExportScope,
    validationReport: MakerValidationReport,
    previewText: String,
    isPreviewGenerating: Boolean = false,
    previewError: String? = null,
    isBusy: Boolean = false,
    onSelectFormat: (BackupMakerExportFormat) -> Unit,
    onSelectScope: (BackupExportScope) -> Unit,
    onCopyPreview: () -> Unit,
    onSharePreview: () -> Unit,
    onTriggerExport: (BackupMakerExportFormat) -> Unit,
    onOpenDetailsSection: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val cardBg = theme.cardContainerColor()
    val cardShape = RoundedCornerShape(theme.cardRadius)
    val chipShape = RoundedCornerShape(theme.buttonRadius)

    Column(verticalArrangement = Arrangement.spacedBy(theme.cardSpacing)) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.border, cardShape),
            colors = CardDefaults.cardColors(containerColor = cardBg),
            shape = cardShape
        ) {
            Column(
                modifier = Modifier.padding(theme.cardPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "PREVIEW FORMAT & EXPORT SCOPE",
                    color = theme.accent,
                    fontFamily = theme.fontCategoryHeader,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BackupMakerExportFormat.entries.forEach { fmt ->
                        val sel = fmt == selectedFormat
                        Box(
                            modifier = Modifier
                                .clip(chipShape)
                                .background(if (sel) theme.accentContainer else theme.inputBackground)
                                .border(1.dp, if (sel) theme.accent else theme.border, chipShape)
                                .clickable { onSelectFormat(fmt) }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = fmt.title,
                                color = if (sel) theme.accent else theme.textSecondary,
                                fontFamily = theme.fontButton,
                                fontSize = theme.scaledSp(11f),
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BackupExportScope.entries.forEach { sc ->
                        val sel = sc == selectedScope
                        Box(
                            modifier = Modifier
                                .clip(chipShape)
                                .background(if (sel) theme.infoContainer else theme.inputBackground)
                                .border(1.dp, if (sel) theme.infoColor else theme.border, chipShape)
                                .clickable { onSelectScope(sc) }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = sc.label,
                                color = if (sel) theme.infoColor else theme.textSecondary,
                                fontFamily = theme.fontButton,
                                fontSize = theme.scaledSp(10.5f),
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                Text(
                    text = "Scope includes ${validationReport.exportedUniversalCount} universal flags • ${validationReport.exportedSubFlagCount} subflags",
                    color = theme.textSecondary,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(11.5f)
                )
            }
        }

        ValidationReportBannerCard(
            report = validationReport,
            onFixMetadata = onOpenDetailsSection
        )

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.border, cardShape),
            colors = CardDefaults.cardColors(containerColor = cardBg),
            shape = cardShape
        ) {
            Column(
                modifier = Modifier.padding(theme.cardPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isPreviewGenerating) "GENERATING PREVIEW..." else "LIVE GENERATED OUTPUT (${selectedFormat.badge})",
                        color = theme.infoColor,
                        fontFamily = theme.fontCategoryHeader,
                        fontSize = theme.scaledSp(11f),
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = onCopyPreview, enabled = !isPreviewGenerating) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, tint = theme.infoColor, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copy", color = theme.infoColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                        }
                        TextButton(onClick = onSharePreview, enabled = !isPreviewGenerating) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = theme.accent, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Share", color = theme.accent, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                        }
                    }
                }
                if (isPreviewGenerating) {
                    androidx.compose.material3.LinearProgressIndicator(
                        color = theme.infoColor,
                        trackColor = theme.progressTrack,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (!previewError.isNullOrBlank()) {
                    Text(
                        text = "Preview error: $previewError",
                        color = theme.errorColor,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(11f)
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 380.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.inputBackground)
                        .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                        .horizontalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    Text(
                        text = if (previewText.isEmpty() && isPreviewGenerating) "Building preview in background..." else previewText,
                        color = theme.textPrimary,
                        fontSize = theme.scaledSp(11f),
                        fontFamily = theme.fontFlagCode
                    )
                }
                Button(
                    onClick = { onTriggerExport(selectedFormat) },
                    enabled = validationReport.isValid && !isBusy,
                    colors = theme.primaryButtonColors(),
                    shape = RoundedCornerShape(theme.buttonRadius),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Save ${selectedFormat.defaultFileName}",
                        fontFamily = theme.fontButton,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun BackupMakerExportSection(
    selectedScope: BackupExportScope,
    validationReportsByFormat: Map<BackupMakerExportFormat, MakerValidationReport>,
    exportHistory: List<BackupMakerExportHistoryEntry>,
    isBusy: Boolean = false,
    onSelectScope: (BackupExportScope) -> Unit,
    onExportFormat: (BackupMakerExportFormat) -> Unit,
    onPreviewFormat: (BackupMakerExportFormat) -> Unit,
    onOpenDetailsSection: () -> Unit,
    onPreviewReport: (String) -> Unit,
    onExportReport: (String) -> Unit,
    onRestoreExportHistory: (BackupMakerExportHistoryEntry) -> Unit
) {
    val theme = LocalMetaTheme.current
    val cardBg = theme.cardContainerColor()
    val cardShape = RoundedCornerShape(theme.cardRadius)
    val chipShape = RoundedCornerShape(theme.buttonRadius)
    val fmtTime = remember { SimpleDateFormat("MMM dd HH:mm", Locale.US) }

    Column(verticalArrangement = Arrangement.spacedBy(theme.cardSpacing)) {
        // Export Scope Selector
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.border, cardShape),
            colors = CardDefaults.cardColors(containerColor = cardBg),
            shape = cardShape
        ) {
            Column(
                modifier = Modifier.padding(theme.cardPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "SELECT EXPORT SCOPE",
                    color = theme.accent,
                    fontFamily = theme.fontCategoryHeader,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BackupExportScope.entries.forEach { sc ->
                        val sel = sc == selectedScope
                        Box(
                            modifier = Modifier
                                .clip(chipShape)
                                .background(if (sel) theme.accentContainer else theme.inputBackground)
                                .border(1.dp, if (sel) theme.accent else theme.border, chipShape)
                                .clickable { onSelectScope(sc) }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = sc.label,
                                color = if (sel) theme.accent else theme.textSecondary,
                                fontFamily = theme.fontButton,
                                fontSize = theme.scaledSp(11f),
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // 4 Strictly Separated Export Format Cards
        BackupMakerExportFormat.entries.forEach { format ->
            val report = validationReportsByFormat[format]
            val isValid = report?.isValid ?: true
            val errors = report?.issues?.filter { it.severity == MakerValidationSeverity.ERROR }.orEmpty()
            val warnings = report?.issues?.filter { it.severity == MakerValidationSeverity.WARNING }.orEmpty()

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        theme.cardBorderWidth,
                        if (isValid) theme.accentBorder else theme.errorColor.copy(alpha = 0.7f),
                        cardShape
                    )
                    .testTag("export_card_${format.name}"),
                colors = CardDefaults.cardColors(containerColor = cardBg),
                shape = cardShape
            ) {
                Column(
                    modifier = Modifier.padding(theme.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = format.title,
                                color = theme.textPrimary,
                                fontFamily = theme.fontHeading,
                                fontSize = theme.scaledSp(14f),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Default filename: ${format.defaultFileName}",
                                color = theme.textTertiary,
                                fontFamily = theme.fontBody,
                                fontSize = theme.scaledSp(11f)
                            )
                        }
                        if (isValid) {
                            Icon(Icons.Default.CheckCircle, contentDescription = "Ready", tint = theme.accent, modifier = Modifier.size(20.dp))
                        } else {
                            Icon(Icons.Default.Error, contentDescription = "Requires metadata", tint = theme.errorColor, modifier = Modifier.size(20.dp))
                        }
                    }

                    Text(
                        text = "${report?.exportedUniversalCount ?: 0} universal flags • ${report?.exportedSubFlagCount ?: 0} subflags (${selectedScope.label})",
                        color = theme.textSecondary,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(11.5f)
                    )

                    if (errors.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(theme.errorContainer)
                                .border(1.dp, theme.errorColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            errors.forEach { issue ->
                                Text(
                                    text = "• ${issue.message}",
                                    color = theme.errorContent,
                                    fontFamily = theme.fontBody,
                                    fontSize = theme.scaledSp(10.5f)
                                )
                            }
                        }
                    }
                    if (warnings.isNotEmpty()) {
                        warnings.forEach { w ->
                            Text(
                                text = "⚠ ${w.message}",
                                color = theme.updatedColor,
                                fontFamily = theme.fontBody,
                                fontSize = theme.scaledSp(10.5f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onPreviewFormat(format) },
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier.weight(0.8f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Preview, contentDescription = null, tint = theme.infoColor, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Preview", color = theme.infoColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                        }

                        if (!isValid && (format == BackupMakerExportFormat.INSTA_AIR || format == BackupMakerExportFormat.HUSH_GRAM || format == BackupMakerExportFormat.IBACKUP)) {
                            OutlinedButton(
                                onClick = onOpenDetailsSection,
                                shape = RoundedCornerShape(theme.buttonRadius),
                                modifier = Modifier.weight(1.2f).heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, tint = theme.updatedColor, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Fill ${format.badge} Metadata", color = theme.updatedColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                            }
                        } else {
                            Button(
                                onClick = { onExportFormat(format) },
                                enabled = isValid && !isBusy,
                                colors = theme.primaryButtonColors(),
                                shape = RoundedCornerShape(theme.buttonRadius),
                                modifier = Modifier.weight(1.2f).heightIn(min = 48.dp).testTag("btn_export_${format.name}")
                            ) {
                                Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Export ${format.extension}", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(11.5f))
                            }
                        }
                    }
                }
            }
        }

        // Diagnostic & Quality Reports
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.border, cardShape),
            colors = CardDefaults.cardColors(containerColor = cardBg),
            shape = cardShape
        ) {
            Column(
                modifier = Modifier.padding(theme.cardPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "SPECIALIZED ANALYSIS & VALIDATION REPORTS",
                    color = theme.infoColor,
                    fontFamily = theme.fontCategoryHeader,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.Bold
                )
                listOf(
                    "analysis" to "Backup Analysis Report",
                    "validation" to "Validation Report",
                    "unknown" to "Unknown Flags Report",
                    "duplicates" to "Duplicates Report",
                    "missing_mapping" to "Missing Mapping Report"
                ).forEach { (kind, label) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            color = theme.textPrimary,
                            fontFamily = theme.fontBody,
                            fontSize = theme.scaledSp(12f),
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { onPreviewReport(kind) }) {
                            Text("View", color = theme.infoColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                        }
                        TextButton(onClick = { onExportReport(kind) }) {
                            Text("Save JSON", color = theme.accent, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                        }
                    }
                }
            }
        }

        // Recent Export History
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(theme.cardBorderWidth, theme.border, cardShape),
            colors = CardDefaults.cardColors(containerColor = cardBg),
            shape = cardShape
        ) {
            Column(
                modifier = Modifier.padding(theme.cardPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "RECENT EXPORT HISTORY (${exportHistory.size})",
                    color = theme.accent,
                    fontFamily = theme.fontCategoryHeader,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.Bold
                )
                if (exportHistory.isEmpty()) {
                    Text(
                        text = "No exports recorded yet.",
                        color = theme.textTertiary,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(11f)
                    )
                } else {
                    exportHistory.take(10).forEach { item ->
                        HorizontalDivider(color = theme.divider)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${item.fileName} (${item.format.badge})",
                                    color = theme.textPrimary,
                                    fontFamily = theme.fontBody,
                                    fontSize = theme.scaledSp(12f),
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${item.universalCount} flags • ${item.subFlagCount} subs • ${fmtTime.format(Date(item.exportedAt))}",
                                    color = theme.textTertiary,
                                    fontFamily = theme.fontBody,
                                    fontSize = theme.scaledSp(10f)
                                )
                            }
                            if (item.snapshotPayload.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { onRestoreExportHistory(item) },
                                    shape = RoundedCornerShape(theme.buttonRadius),
                                    modifier = Modifier.heightIn(min = 40.dp)
                                ) {
                                    Icon(Icons.Default.Restore, contentDescription = null, tint = theme.accent, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("Restore", color = theme.accent, fontFamily = theme.fontButton, fontSize = theme.scaledSp(10.5f))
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
private fun ValidationReportBannerCard(
    report: MakerValidationReport,
    onFixMetadata: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val hasErrors = !report.isValid
    val hasWarnings = report.issues.any { it.severity == MakerValidationSeverity.WARNING }
    val borderColor = when {
        hasErrors -> theme.errorColor
        hasWarnings -> theme.updatedColor
        else -> theme.accent
    }
    val cardShape = RoundedCornerShape(theme.cardRadius)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(theme.cardBorderWidth, borderColor.copy(alpha = 0.65f), cardShape),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
        shape = cardShape
    ) {
        Column(
            modifier = Modifier.padding(theme.cardPadding),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = when {
                        hasErrors -> Icons.Default.Error
                        hasWarnings -> Icons.Default.Warning
                        else -> Icons.Default.CheckCircle
                    },
                    contentDescription = null,
                    tint = borderColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = when {
                        hasErrors -> "${report.format.badge} Validation Failed"
                        hasWarnings -> "${report.format.badge} Ready (with Warnings)"
                        else -> "${report.format.badge} Structure Validated"
                    },
                    color = borderColor,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(12.5f),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (hasErrors) {
                    TextButton(onClick = onFixMetadata) {
                        Text("Edit Details", color = theme.accent, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                    }
                }
            }
            report.issues.forEach { issue ->
                Text(
                    text = "• ${issue.message}",
                    color = if (issue.severity == MakerValidationSeverity.ERROR) theme.errorColor else theme.textSecondary,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(11f)
                )
            }
        }
    }
}
