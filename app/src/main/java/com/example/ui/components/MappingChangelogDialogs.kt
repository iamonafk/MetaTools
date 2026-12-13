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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.model.AppScreenTarget
import com.example.model.CategoryOrderMode
import com.example.model.ChangelogSortMode
import com.example.model.ChangelogTemplateConfig
import com.example.model.SavedChangelogRecord
import com.example.ui.theme.LocalMetaTheme
import com.example.ui.theme.ScreenThemeScope
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChangelogTemplateEditorDialog(
    initialTemplate: ChangelogTemplateConfig,
    onDismiss: () -> Unit,
    onSaveTemplate: (ChangelogTemplateConfig) -> Unit,
    onDeleteTemplate: (String) -> Unit,
    onRestoreDefaults: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val theme = LocalMetaTheme.current
            var draft by remember(initialTemplate) { mutableStateOf(initialTemplate) }
            var confirmDelete by remember { mutableStateOf(false) }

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
                        Text(
                            text = "Changelog Template Settings",
                            color = theme.textPrimary,
                            fontFamily = theme.fontDialog,
                            fontSize = theme.scaledSp(15.5f),
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = theme.textSecondary)
                        }
                    }

                    OutlinedTextField(
                        value = draft.name,
                        onValueChange = { draft = draft.copy(name = it) },
                        label = { Text("Template Name", fontSize = theme.scaledSp(11f)) },
                        singleLine = true,
                        colors = theme.outlinedFieldColors(theme.inputBackground),
                        shape = RoundedCornerShape(theme.searchRadius),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = "VISIBLE SECTIONS",
                        color = theme.accent,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(11f),
                        fontWeight = FontWeight.Bold
                    )

                    TemplateToggleRow("Show Application", draft.showApplication) { draft = draft.copy(showApplication = it) }
                    TemplateToggleRow("Show Version (when set)", draft.showVersion) { draft = draft.copy(showVersion = it) }
                    TemplateToggleRow("Show What's New", draft.showWhatsNew) { draft = draft.copy(showWhatsNew = it) }
                    TemplateToggleRow("Show Updated Flags", draft.showUpdatedFlags) { draft = draft.copy(showUpdatedFlags = it) }
                    TemplateToggleRow("Show Removed", draft.showRemoved) { draft = draft.copy(showRemoved = it) }
                    TemplateToggleRow("Show Summary", draft.showSummary) { draft = draft.copy(showSummary = it) }
                    TemplateToggleRow("Extended Summary Metrics", draft.showExtendedSummary) { draft = draft.copy(showExtendedSummary = it) }

                    HorizontalDivider(color = theme.divider)

                    Text(
                        text = "FORMATTING & IDS",
                        color = theme.accent,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(11f),
                        fontWeight = FontWeight.Bold
                    )
                    TemplateToggleRow("Include Universal Stable IDs", draft.includeStableIds) { draft = draft.copy(includeStableIds = it) }
                    TemplateToggleRow("Include Sub-Flag Codes in Updated", draft.includeSubFlagCodesInUpdated) {
                        draft = draft.copy(includeSubFlagCodesInUpdated = it)
                    }
                    TemplateToggleRow("Show Universal Code Changes", draft.includeUniversalCodeChangesInUpdated) {
                        draft = draft.copy(includeUniversalCodeChangesInUpdated = it)
                    }
                    TemplateToggleRow("Hide Empty Sections", draft.hideEmptySections) { draft = draft.copy(hideEmptySections = it) }
                    TemplateToggleRow("Compact Spacing", draft.compactFormat) { draft = draft.copy(compactFormat = it) }

                    Text(
                        text = "FLAG SORT ORDER",
                        color = theme.textSecondary,
                        fontSize = theme.scaledSp(11f),
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ChangelogSortMode.entries.forEach { mode ->
                            val sel = draft.sortMode == mode
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (sel) theme.accentContainer else theme.inputBackground)
                                    .border(1.dp, if (sel) theme.accent else theme.border, RoundedCornerShape(6.dp))
                                    .clickable { draft = draft.copy(sortMode = mode) }
                                    .padding(horizontal = 9.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = mode.label,
                                    color = if (sel) theme.accent else theme.textSecondary,
                                    fontSize = theme.scaledSp(11f),
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }

                    Text(
                        text = "CATEGORY ORDER",
                        color = theme.textSecondary,
                        fontSize = theme.scaledSp(11f),
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        CategoryOrderMode.entries.forEach { mode ->
                            val sel = draft.categoryOrderMode == mode
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (sel) theme.accentContainer else theme.inputBackground)
                                    .border(1.dp, if (sel) theme.accent else theme.border, RoundedCornerShape(6.dp))
                                    .clickable { draft = draft.copy(categoryOrderMode = mode) }
                                    .padding(horizontal = 9.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = mode.label,
                                    color = if (sel) theme.accent else theme.textSecondary,
                                    fontSize = theme.scaledSp(11f),
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = theme.divider)

                    Text(
                        text = "CUSTOM HEADINGS & SECTION",
                        color = theme.accent,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(11f),
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = draft.whatsNewTitle,
                        onValueChange = { draft = draft.copy(whatsNewTitle = it) },
                        label = { Text("What's New Heading", fontSize = theme.scaledSp(11f)) },
                        singleLine = true,
                        colors = theme.outlinedFieldColors(theme.inputBackground),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draft.updatedFlagsTitle,
                        onValueChange = { draft = draft.copy(updatedFlagsTitle = it) },
                        label = { Text("Updated Flags Heading", fontSize = theme.scaledSp(11f)) },
                        singleLine = true,
                        colors = theme.outlinedFieldColors(theme.inputBackground),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draft.removedTitle,
                        onValueChange = { draft = draft.copy(removedTitle = it) },
                        label = { Text("Removed Heading", fontSize = theme.scaledSp(11f)) },
                        singleLine = true,
                        colors = theme.outlinedFieldColors(theme.inputBackground),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draft.customSectionTitle,
                        onValueChange = { draft = draft.copy(customSectionTitle = it) },
                        label = { Text("Optional Custom Section Title", fontSize = theme.scaledSp(11f)) },
                        singleLine = true,
                        colors = theme.outlinedFieldColors(theme.inputBackground),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draft.customSectionBody,
                        onValueChange = { draft = draft.copy(customSectionBody = it) },
                        label = { Text("Optional Custom Section Notes", fontSize = theme.scaledSp(11f)) },
                        minLines = 2,
                        maxLines = 4,
                        colors = theme.outlinedFieldColors(theme.inputBackground),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onRestoreDefaults()
                                onDismiss()
                            },
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Restore", fontSize = theme.scaledSp(11.5f))
                        }

                        if (!initialTemplate.isBuiltIn) {
                            OutlinedButton(
                                onClick = { confirmDelete = true },
                                shape = RoundedCornerShape(theme.buttonRadius),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, tint = theme.errorColor, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Delete", color = theme.errorColor, fontSize = theme.scaledSp(11.5f))
                            }
                        }
                    }

                    Button(
                        onClick = {
                            onSaveTemplate(draft)
                            onDismiss()
                        },
                        colors = theme.primaryButtonColors(),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("button_save_changelog_template")
                    ) {
                        Text(
                            text = if (initialTemplate.isBuiltIn) "Save as Custom Template" else "Save Template",
                            fontWeight = FontWeight.Bold,
                            fontSize = theme.scaledSp(12.5f)
                        )
                    }
                }
            }

            if (confirmDelete) {
                AlertDialog(
                    onDismissRequest = { confirmDelete = false },
                    containerColor = theme.dialog,
                    title = { Text("Delete Template?", color = theme.textPrimary) },
                    text = { Text("Remove custom template '${initialTemplate.name}'?", color = theme.textSecondary) },
                    confirmButton = {
                        TextButton(onClick = {
                            confirmDelete = false
                            onDeleteTemplate(initialTemplate.id)
                            onDismiss()
                        }) { Text("Delete", color = theme.errorColor, fontWeight = FontWeight.Bold) }
                    },
                    dismissButton = {
                        TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = theme.textSecondary) }
                    }
                )
            }
        }
    }
}

@Composable
private fun TemplateToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = theme.textPrimary,
            fontSize = theme.scaledSp(12f),
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = theme.switchColors()
        )
    }
}

@Composable
fun SaveChangelogTitleDialog(
    defaultTitle: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val theme = LocalMetaTheme.current
            var title by remember(defaultTitle) { mutableStateOf(defaultTitle) }
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.dialogRadius)),
                colors = CardDefaults.cardColors(containerColor = theme.dialog),
                shape = RoundedCornerShape(theme.dialogRadius)
            ) {
                Column(
                    modifier = Modifier.padding(theme.dialogPadding),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Save Changelog to Library",
                        color = theme.textPrimary,
                        fontFamily = theme.fontDialog,
                        fontSize = theme.scaledSp(15f),
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Changelog Title", fontSize = theme.scaledSp(11.5f)) },
                        singleLine = true,
                        colors = theme.outlinedFieldColors(theme.inputBackground),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text("Cancel", color = theme.textSecondary)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onSave(title)
                                onDismiss()
                            },
                            colors = theme.primaryButtonColors(),
                            shape = RoundedCornerShape(theme.buttonRadius)
                        ) {
                            Text("Save", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SavedChangelogRevisionsDialog(
    record: SavedChangelogRecord,
    onDismiss: () -> Unit,
    onLoadRevisionText: (String) -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val theme = LocalMetaTheme.current
            val fmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }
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
                        .padding(theme.dialogPadding),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Revisions (${record.revisions.size})",
                            color = theme.textPrimary,
                            fontFamily = theme.fontDialog,
                            fontSize = theme.scaledSp(15f),
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = theme.textSecondary)
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (record.revisions.isEmpty()) {
                            Text(
                                text = "Current snapshot only.",
                                color = theme.textSecondary,
                                fontSize = theme.scaledSp(12f)
                            )
                        } else {
                            record.revisions.forEach { rev ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(theme.inputBackground)
                                        .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Rev #${rev.revisionNumber} • ${rev.note.ifBlank { "Snapshot" }}",
                                            color = theme.textPrimary,
                                            fontSize = theme.scaledSp(12f),
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = fmt.format(Date(rev.savedAt)),
                                            color = theme.textTertiary,
                                            fontSize = theme.scaledSp(10.5f)
                                        )
                                    }
                                    Text(
                                        text = rev.txtContent.take(160).replace('\n', ' '),
                                        color = theme.textSecondary,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = theme.scaledSp(10.5f),
                                        maxLines = 2
                                    )
                                    TextButton(
                                        onClick = {
                                            onLoadRevisionText(rev.txtContent)
                                            onDismiss()
                                        },
                                        modifier = Modifier.align(Alignment.End)
                                    ) {
                                        Text("Restore Revision", color = theme.accent, fontSize = theme.scaledSp(11.5f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
