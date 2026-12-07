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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BackupExportScope
import com.example.model.BackupMakerExportFormat
import com.example.model.BackupMakerExportHistoryEntry
import com.example.model.MakerValidationReport
import com.example.model.MakerValidationSeverity
import com.example.ui.theme.AccentGreen
import com.example.ui.theme.AccentGreenContainer
import com.example.ui.theme.AmoledBackground
import com.example.ui.theme.AmoledBorder
import com.example.ui.theme.AmoledCard
import com.example.ui.theme.DangerRed
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.UpdatedOrange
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
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth().border(1.dp, AmoledBorder, RoundedCornerShape(12.dp)),
            colors = CardDefaults.cardColors(containerColor = AmoledCard),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("PREVIEW FORMAT & EXPORT SCOPE", color = AccentGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BackupMakerExportFormat.entries.forEach { fmt ->
                        val sel = fmt == selectedFormat
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) AccentGreenContainer else AmoledBackground)
                                .border(1.dp, if (sel) AccentGreen else AmoledBorder, RoundedCornerShape(8.dp))
                                .clickable { onSelectFormat(fmt) }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(fmt.title, color = if (sel) AccentGreen else TextSecondary, fontSize = 11.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, maxLines = 1, softWrap = false)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BackupExportScope.entries.forEach { sc ->
                        val sel = sc == selectedScope
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) InfoBlue.copy(alpha = 0.18f) else AmoledBackground)
                                .border(1.dp, if (sel) InfoBlue else AmoledBorder, RoundedCornerShape(8.dp))
                                .clickable { onSelectScope(sc) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(sc.label, color = if (sel) InfoBlue else TextSecondary, fontSize = 10.5.sp, maxLines = 1, softWrap = false)
                        }
                    }
                }
                Text(
                    text = "Scope includes ${validationReport.exportedUniversalCount} universal flags • ${validationReport.exportedSubFlagCount} subflags",
                    color = TextSecondary,
                    fontSize = 11.5.sp
                )
            }
        }

        ValidationReportBannerCard(
            report = validationReport,
            onFixMetadata = onOpenDetailsSection
        )

        Card(
            modifier = Modifier.fillMaxWidth().border(1.dp, AmoledBorder, RoundedCornerShape(12.dp)),
            colors = CardDefaults.cardColors(containerColor = AmoledCard),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (isPreviewGenerating) "GENERATING PREVIEW..." else "LIVE GENERATED OUTPUT (${selectedFormat.badge})",
                        color = InfoBlue,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = onCopyPreview, enabled = !isPreviewGenerating) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, tint = InfoBlue, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copy", color = InfoBlue, fontSize = 11.sp)
                        }
                        TextButton(onClick = onSharePreview, enabled = !isPreviewGenerating) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Share", color = AccentGreen, fontSize = 11.sp)
                        }
                    }
                }
                if (isPreviewGenerating) {
                    androidx.compose.material3.LinearProgressIndicator(
                        color = InfoBlue,
                        trackColor = AmoledBackground,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (!previewError.isNullOrBlank()) {
                    Text(
                        text = "Preview error: $previewError",
                        color = DangerRed,
                        fontSize = 11.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 380.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(AmoledBackground)
                        .border(1.dp, AmoledBorder, RoundedCornerShape(8.dp))
                        .horizontalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    Text(
                        text = if (previewText.isEmpty() && isPreviewGenerating) "Building preview in background..." else previewText,
                        color = TextPrimary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Button(
                    onClick = { onTriggerExport(selectedFormat) },
                    enabled = validationReport.isValid && !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentGreen,
                        contentColor = Color.Black,
                        disabledContainerColor = AmoledBorder,
                        disabledContentColor = TextTertiary
                    ),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save ${selectedFormat.defaultFileName}", fontWeight = FontWeight.Bold)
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
    val fmtTime = remember { SimpleDateFormat("MMM dd HH:mm", Locale.US) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Export Scope Selector
        Card(
            modifier = Modifier.fillMaxWidth().border(1.dp, AmoledBorder, RoundedCornerShape(12.dp)),
            colors = CardDefaults.cardColors(containerColor = AmoledCard),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("SELECT EXPORT SCOPE", color = AccentGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BackupExportScope.entries.forEach { sc ->
                        val sel = sc == selectedScope
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) AccentGreenContainer else AmoledBackground)
                                .border(1.dp, if (sel) AccentGreen else AmoledBorder, RoundedCornerShape(8.dp))
                                .clickable { onSelectScope(sc) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(sc.label, color = if (sel) AccentGreen else TextSecondary, fontSize = 11.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, maxLines = 1, softWrap = false)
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
                        1.dp,
                        if (isValid) AccentGreen.copy(alpha = 0.5f) else DangerRed.copy(alpha = 0.7f),
                        RoundedCornerShape(12.dp)
                    )
                    .testTag("export_card_${format.name}"),
                colors = CardDefaults.cardColors(containerColor = AmoledCard),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(format.title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text("Default filename: ${format.defaultFileName}", color = TextTertiary, fontSize = 11.sp)
                        }
                        if (isValid) {
                            Icon(Icons.Default.CheckCircle, contentDescription = "Ready", tint = AccentGreen, modifier = Modifier.size(20.dp))
                        } else {
                            Icon(Icons.Default.Error, contentDescription = "Requires metadata", tint = DangerRed, modifier = Modifier.size(20.dp))
                        }
                    }

                    Text(
                        text = "${report?.exportedUniversalCount ?: 0} universal flags • ${report?.exportedSubFlagCount ?: 0} subflags (${selectedScope.label})",
                        color = TextSecondary,
                        fontSize = 11.5.sp
                    )

                    if (errors.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(DangerRed.copy(alpha = 0.1f))
                                .border(1.dp, DangerRed.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            errors.forEach { issue ->
                                Text("• ${issue.message}", color = DangerRed, fontSize = 10.5.sp)
                            }
                        }
                    }
                    if (warnings.isNotEmpty()) {
                        warnings.forEach { w ->
                            Text("⚠ ${w.message}", color = UpdatedOrange, fontSize = 10.5.sp)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onPreviewFormat(format) },
                            modifier = Modifier.weight(0.8f).heightIn(min = 46.dp)
                        ) {
                            Icon(Icons.Default.Preview, contentDescription = null, tint = InfoBlue, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Preview", color = InfoBlue, fontSize = 11.5.sp)
                        }

                        if (!isValid && (format == BackupMakerExportFormat.INSTA_AIR || format == BackupMakerExportFormat.HUSH_GRAM || format == BackupMakerExportFormat.IBACKUP)) {
                            OutlinedButton(
                                onClick = onOpenDetailsSection,
                                modifier = Modifier.weight(1.2f).heightIn(min = 46.dp)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, tint = UpdatedOrange, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Fill ${format.badge} Metadata", color = UpdatedOrange, fontSize = 11.5.sp)
                            }
                        } else {
                            Button(
                                onClick = { onExportFormat(format) },
                                enabled = isValid && !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black),
                                modifier = Modifier.weight(1.2f).heightIn(min = 46.dp).testTag("btn_export_${format.name}")
                            ) {
                                Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Export ${format.extension}", fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                            }
                        }
                    }
                }
            }
        }

        // Diagnostic & Quality Reports
        Card(
            modifier = Modifier.fillMaxWidth().border(1.dp, AmoledBorder, RoundedCornerShape(12.dp)),
            colors = CardDefaults.cardColors(containerColor = AmoledCard),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("SPECIALIZED ANALYSIS & VALIDATION REPORTS", color = InfoBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                        Text(label, color = TextPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = { onPreviewReport(kind) }) { Text("View", color = InfoBlue, fontSize = 11.sp) }
                        TextButton(onClick = { onExportReport(kind) }) { Text("Save JSON", color = AccentGreen, fontSize = 11.sp) }
                    }
                }
            }
        }

        // Recent Export History
        Card(
            modifier = Modifier.fillMaxWidth().border(1.dp, AmoledBorder, RoundedCornerShape(12.dp)),
            colors = CardDefaults.cardColors(containerColor = AmoledCard),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("RECENT EXPORT HISTORY (${exportHistory.size})", color = AccentGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                if (exportHistory.isEmpty()) {
                    Text("No exports recorded yet.", color = TextTertiary, fontSize = 11.sp)
                } else {
                    exportHistory.take(10).forEach { item ->
                        HorizontalDivider(color = AmoledBorder)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${item.fileName} (${item.format.badge})", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${item.universalCount} flags • ${item.subFlagCount} subs • ${fmtTime.format(Date(item.exportedAt))}",
                                    color = TextTertiary,
                                    fontSize = 10.sp
                                )
                            }
                            if (item.snapshotPayload.isNotBlank()) {
                                OutlinedButton(onClick = { onRestoreExportHistory(item) }, modifier = Modifier.heightIn(min = 36.dp)) {
                                    Icon(Icons.Default.Restore, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("Restore", color = AccentGreen, fontSize = 10.5.sp)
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
    val hasErrors = !report.isValid
    val hasWarnings = report.issues.any { it.severity == MakerValidationSeverity.WARNING }
    val borderColor = when {
        hasErrors -> DangerRed
        hasWarnings -> UpdatedOrange
        else -> AccentGreen
    }
    Card(
        modifier = Modifier.fillMaxWidth().border(1.dp, borderColor.copy(alpha = 0.65f), RoundedCornerShape(12.dp)),
        colors = CardDefaults.cardColors(containerColor = AmoledCard),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (hasErrors) {
                    TextButton(onClick = onFixMetadata) {
                        Text("Edit Details", color = AccentGreen, fontSize = 11.sp)
                    }
                }
            }
            report.issues.forEach { issue ->
                Text(
                    text = "• ${issue.message}",
                    color = if (issue.severity == MakerValidationSeverity.ERROR) DangerRed else TextSecondary,
                    fontSize = 11.sp
                )
            }
        }
    }
}
