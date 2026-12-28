package com.example.ui.screens.backupchangelog

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.backupchangelog.BackupChangelogEngine
import com.example.model.BackupChangelogProject
import com.example.model.ChangelogExportOptions
import com.example.model.ChangelogIssueSeverity
import com.example.ui.screens.tools.ToolBadgeChip
import com.example.ui.screens.tools.ToolConfirmDialog
import com.example.ui.screens.tools.ToolEmptyState
import com.example.ui.screens.tools.ToolMonospaceBox
import com.example.ui.screens.tools.ToolPrimaryButton
import com.example.ui.screens.tools.ToolSecondaryButton
import com.example.ui.screens.tools.ToolSectionCard
import com.example.ui.screens.tools.ToolTextField
import com.example.ui.screens.tools.copyToolText
import com.example.ui.screens.tools.formatToolTimestamp
import com.example.ui.screens.tools.readUriTextSafe
import com.example.ui.screens.tools.shareToolText
import com.example.ui.screens.tools.writeUriTextSafe
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.BackupChangelogsUiState
import com.example.viewmodel.BackupChangelogsViewModel

@Composable
fun BackupChangelogPreviewExportTab(
    state: BackupChangelogsUiState,
    vm: BackupChangelogsViewModel
) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val project = state.project

    var customFileName by remember(project.resolvedBackupFile()) {
        mutableStateOf(
            project.resolvedBackupFile()
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .ifBlank { "metatools_changelog" }
        )
    }
    var selectedCategories by remember { mutableStateOf<Set<String>>(emptySet()) }
    var compactFormat by remember { mutableStateOf(false) }
    var showValidationDialog by remember { mutableStateOf(false) }
    var showCategoryCopyDialog by remember { mutableStateOf(false) }

    val options = remember(project.includeHeader, project.includeNote, selectedCategories, customFileName, compactFormat) {
        ChangelogExportOptions(
            fileName = customFileName.ifBlank { "metatools_changelog" },
            includeHeader = project.includeHeader,
            includeNote = project.includeNote,
            selectedCategories = selectedCategories,
            compactFormat = compactFormat
        )
    }

    val previewText = remember(project, options) {
        BackupChangelogEngine.buildOutputText(project, options)
    }
    val validationIssues = remember(project) {
        BackupChangelogEngine.validateProject(project)
    }
    val availableCats = remember(project.entries, project.hiddenCategories) {
        project.entries.filter { it.category !in project.hiddenCategories }.map { it.category }.distinct()
    }

    val txtLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            writeUriTextSafe(context, uri, previewText)
                .onSuccess {
                    vm.recordExport("TXT", "${options.fileName}.txt")
                    vm.postStatus("Exported TXT changelog.")
                }
                .onFailure { vm.postError("TXT export failed: ${it.message}") }
        }
    }
    val mdLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        if (uri != null) {
            val md = BackupChangelogEngine.buildMarkdown(project, options)
            writeUriTextSafe(context, uri, md)
                .onSuccess {
                    vm.recordExport("MD", "${options.fileName}.md")
                    vm.postStatus("Exported Markdown changelog.")
                }
                .onFailure { vm.postError("Markdown export failed: ${it.message}") }
        }
    }
    val htmlLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/html")) { uri ->
        if (uri != null) {
            val html = BackupChangelogEngine.buildHtml(project, options)
            writeUriTextSafe(context, uri, html)
                .onSuccess {
                    vm.recordExport("HTML", "${options.fileName}.html")
                    vm.postStatus("Exported HTML changelog.")
                }
                .onFailure { vm.postError("HTML export failed: ${it.message}") }
        }
    }
    val jsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            writeUriTextSafe(context, uri, vm.exportProjectJson())
                .onSuccess {
                    vm.recordExport("JSON", "${options.fileName}.json")
                    vm.postStatus("Exported JSON project file.")
                }
                .onFailure { vm.postError("JSON export failed: ${it.message}") }
        }
    }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            vm.exportPdfToUri(uri, options)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = theme.screenHorizontalPadding, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Validation Summary Card
        item(key = "validation_card") {
            val errorCount = validationIssues.count { it.severity == ChangelogIssueSeverity.ERROR }
            val warnCount = validationIssues.count { it.severity == ChangelogIssueSeverity.WARNING }
            val statusColor = when {
                errorCount > 0 -> Color(0xFFFF6B6B)
                warnCount > 0 -> Color(0xFFFFB74D)
                else -> theme.accent
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(statusColor.copy(alpha = 0.12f))
                    .border(0.8.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .clickable { showValidationDialog = true }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = when {
                        errorCount > 0 -> Icons.Default.ErrorOutline
                        warnCount > 0 -> Icons.Default.Warning
                        else -> Icons.Default.CheckCircle
                    },
                    contentDescription = null,
                    tint = statusColor
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (validationIssues.isEmpty()) "Ready to Export — All Checks Passed" else "Quality Checklist: ${validationIssues.size} item${if (validationIssues.size == 1) "" else "s"}",
                        color = theme.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text("Tap to review pre-export validation details.", color = theme.textSecondary, fontSize = 11.5.sp)
                }
            }
        }

        // Export Options
        item(key = "export_options") {
            ToolSectionCard(title = "Export & Selective Filter") {
                ToolTextField(
                    value = customFileName,
                    onValueChange = { customFileName = it },
                    label = "Custom Filename (without extension)",
                    singleLine = true,
                    modifier = Modifier.testTag("input_export_filename")
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = project.includeHeader,
                        onClick = { vm.setIncludeHeader(!project.includeHeader) },
                        label = { Text("Include Header", fontSize = 11.5.sp) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = theme.accentContainer, selectedLabelColor = theme.accent)
                    )
                    FilterChip(
                        selected = project.includeNote,
                        onClick = { vm.setIncludeNote(!project.includeNote) },
                        label = { Text("Include Note", fontSize = 11.5.sp) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = theme.accentContainer, selectedLabelColor = theme.accent)
                    )
                    FilterChip(
                        selected = compactFormat,
                        onClick = { compactFormat = !compactFormat },
                        label = { Text("Compact Spacing", fontSize = 11.5.sp) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = theme.accentContainer, selectedLabelColor = theme.accent)
                    )
                }
                if (availableCats.isNotEmpty()) {
                    Text("Selective Category Export (empty = all visible):", color = theme.textTertiary, fontSize = 11.sp)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableCats.forEach { cat ->
                            val selected = cat in selectedCategories
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedCategories = if (selected) selectedCategories - cat else selectedCategories + cat
                                },
                                label = { Text(cat, fontSize = 11.sp, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = theme.accentContainer, selectedLabelColor = theme.accent)
                            )
                        }
                    }
                }
            }
        }

        // Copy Actions
        item(key = "copy_actions") {
            ToolSectionCard(title = "Copy Options") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ToolPrimaryButton(
                        text = "Copy Complete",
                        icon = Icons.Default.ContentCopy,
                        onClick = {
                            val msg = copyToolText(context, "Complete Changelog", previewText)
                            vm.recordExport("COPY", "Complete")
                            vm.postStatus(msg)
                        },
                        modifier = Modifier.testTag("btn_copy_complete")
                    )
                    ToolSecondaryButton(
                        text = "Header Only",
                        icon = Icons.Default.ContentCopy,
                        onClick = {
                            val msg = copyToolText(context, "Header", BackupChangelogEngine.buildHeaderText(project))
                            vm.recordExport("COPY", "Header")
                            vm.postStatus(msg)
                        }
                    )
                    ToolSecondaryButton(
                        text = "Change Logs Only",
                        icon = Icons.Default.ContentCopy,
                        onClick = {
                            val msg = copyToolText(context, "Change Logs", BackupChangelogEngine.buildChangeLogsText(project, options))
                            vm.recordExport("COPY", "ChangeLogs")
                            vm.postStatus(msg)
                        }
                    )
                    ToolSecondaryButton(
                        text = "Category",
                        icon = Icons.Default.ContentCopy,
                        enabled = availableCats.isNotEmpty(),
                        onClick = { showCategoryCopyDialog = true }
                    )
                    ToolSecondaryButton(
                        text = "Note Only",
                        icon = Icons.Default.ContentCopy,
                        enabled = project.note.isNotBlank(),
                        onClick = {
                            val msg = copyToolText(context, "Note", "Note:\n${project.note.trim()}")
                            vm.recordExport("COPY", "Note")
                            vm.postStatus(msg)
                        }
                    )
                    ToolSecondaryButton(
                        text = "Plain Text",
                        icon = Icons.Default.ContentCopy,
                        onClick = {
                            val msg = copyToolText(context, "Plain Changelog", BackupChangelogEngine.buildPlainText(project, options))
                            vm.recordExport("COPY", "Plain")
                            vm.postStatus(msg)
                        }
                    )
                }
            }
        }

        // Export Actions
        item(key = "export_actions") {
            ToolSectionCard(title = "Export & Share") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ToolPrimaryButton(
                        text = "Export PDF",
                        icon = Icons.Default.PictureAsPdf,
                        onClick = { pdfLauncher.launch("${options.fileName}.pdf") },
                        modifier = Modifier.testTag("btn_export_pdf")
                    )
                    ToolSecondaryButton(
                        text = "TXT",
                        icon = Icons.Default.Description,
                        onClick = { txtLauncher.launch("${options.fileName}.txt") }
                    )
                    ToolSecondaryButton(
                        text = "Markdown",
                        icon = Icons.Default.Download,
                        onClick = { mdLauncher.launch("${options.fileName}.md") }
                    )
                    ToolSecondaryButton(
                        text = "HTML",
                        icon = Icons.Default.Download,
                        onClick = { htmlLauncher.launch("${options.fileName}.html") }
                    )
                    ToolSecondaryButton(
                        text = "JSON Project",
                        icon = Icons.Default.Save,
                        onClick = { jsonLauncher.launch("${options.fileName}.json") }
                    )
                    ToolSecondaryButton(
                        text = "Share",
                        icon = Icons.Default.Share,
                        onClick = {
                            shareToolText(context, project.resolvedBackupFile().ifBlank { "Backup Changelog" }, previewText)
                            vm.recordExport("SHARE", options.fileName)
                        }
                    )
                }
            }
        }

        // Live Exact Output Preview
        item(key = "live_preview") {
            ToolSectionCard(
                title = "Live Formatted Preview",
                subtitle = "${previewText.length} characters • Exact release output"
            ) {
                ToolMonospaceBox(text = previewText.ifBlank { "(Empty — add header fields or suggestions)" }, horizontalScroll = false)
            }
        }

        // Export History
        item(key = "export_history") {
            ToolSectionCard(title = "Recent Export & Copy History (${state.exportHistory.size})") {
                if (state.exportHistory.isEmpty()) {
                    Text("No exports recorded yet.", color = theme.textSecondary, fontSize = 12.sp)
                } else {
                    state.exportHistory.take(10).forEach { rec ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.fileName, color = theme.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${rec.entryCount} entries • ${rec.categoryCount} cats • ${formatToolTimestamp(rec.exportedAtMs)}", color = theme.textTertiary, fontSize = 11.sp)
                            }
                            ToolBadgeChip(rec.format)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showValidationDialog) {
        AlertDialog(
            onDismissRequest = { showValidationDialog = false },
            containerColor = theme.surface,
            title = { Text("Pre-Export Validation Checklist", color = theme.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                if (validationIssues.isEmpty()) {
                    Text("No issues detected. Your changelog header, date, numbering, and entries look clean.", color = theme.accent, fontSize = 13.sp)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        validationIssues.forEach { issue ->
                            val color = when (issue.severity) {
                                ChangelogIssueSeverity.ERROR -> Color(0xFFFF6B6B)
                                ChangelogIssueSeverity.WARNING -> Color(0xFFFFB74D)
                                ChangelogIssueSeverity.INFO -> theme.infoColor
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(color.copy(alpha = 0.1f))
                                    .padding(8.dp)
                            ) {
                                Text(issue.title, color = color, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                Text(issue.message, color = theme.textSecondary, fontSize = 11.5.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showValidationDialog = false }) { Text("Close", color = theme.accent) }
            }
        )
    }

    if (showCategoryCopyDialog) {
        AlertDialog(
            onDismissRequest = { showCategoryCopyDialog = false },
            containerColor = theme.surface,
            title = { Text("Copy Single Category", color = theme.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    availableCats.forEach { cat ->
                        val items = project.entries.filter { it.category == cat }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(theme.background)
                                .clickable {
                                    val txt = BackupChangelogEngine.buildCategoryText(cat, items)
                                    val msg = copyToolText(context, cat, txt)
                                    vm.recordExport("COPY", "Cat:$cat")
                                    vm.postStatus(msg)
                                    showCategoryCopyDialog = false
                                }
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(cat, color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text("${items.size}", color = theme.accent, fontSize = 12.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCategoryCopyDialog = false }) { Text("Cancel", color = theme.textSecondary) }
            }
        )
    }
}

@Composable
fun BackupChangelogProjectsTab(
    state: BackupChangelogsUiState,
    vm: BackupChangelogsViewModel,
    onOpenBuilder: () -> Unit
) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current

    var searchQuery by remember { mutableStateOf("") }
    var showArchived by remember { mutableStateOf(false) }
    var showSaveAsDialog by remember { mutableStateOf(false) }
    var showSaveTemplateDialog by remember { mutableStateOf(false) }
    var pendingDeleteProject by remember { mutableStateOf<BackupChangelogProject?>(null) }

    val importProjectLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            readUriTextSafe(context, uri)
                .onSuccess { if (vm.importProjectJson(it)) onOpenBuilder() }
                .onFailure { vm.postError("Could not read file: ${it.message}") }
        }
    }

    val filteredProjects = remember(state.projects, searchQuery, showArchived) {
        state.projects
            .filter { it.isArchived == showArchived }
            .filter {
                searchQuery.isBlank() ||
                    it.projectName.contains(searchQuery, true) ||
                    it.resolvedBackupFile().contains(searchQuery, true)
            }
            .sortedWith(compareByDescending<BackupChangelogProject> { it.isFavorite }.thenByDescending { it.updatedAtMs })
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = theme.screenHorizontalPadding, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Active Project Actions
        item(key = "active_project_actions") {
            ToolSectionCard(
                title = "Current Project: ${state.project.projectName}",
                subtitle = if (state.isDirty) "Unsaved edits • Auto-save ${if (state.presets.autoSaveEnabled) "ON" else "OFF"}" else "All changes saved"
            ) {
                ToolTextField(
                    value = state.project.projectName,
                    onValueChange = vm::setProjectName,
                    label = "Project Name",
                    singleLine = true
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ToolPrimaryButton(text = "Save", icon = Icons.Default.Save, onClick = { vm.saveCurrentProjectExplicitly() })
                    ToolSecondaryButton(text = "Save As", icon = Icons.Default.ContentCopy, onClick = { showSaveAsDialog = true })
                    ToolSecondaryButton(text = "New", icon = Icons.Default.Add, onClick = { vm.createNewProject(); onOpenBuilder() })
                    ToolSecondaryButton(text = "Import JSON", icon = Icons.Default.Upload, onClick = { importProjectLauncher.launch(arrayOf("application/json", "*/*")) })
                    ToolSecondaryButton(text = "Save Template", icon = Icons.Default.Save, onClick = { showSaveTemplateDialog = true })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = state.presets.autoSaveEnabled,
                        onCheckedChange = { enabled -> vm.updatePresets { it.copy(autoSaveEnabled = enabled) } }
                    )
                    Text("Auto-save project changes locally", color = theme.textSecondary, fontSize = 12.5.sp)
                }
            }
        }

        // Templates Section
        item(key = "templates_card") {
            ToolSectionCard(
                title = "Templates (${state.allTemplates.size})",
                subtitle = "Start fast with built-in or custom creator layouts."
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.allTemplates.forEach { tpl ->
                        Column(
                            modifier = Modifier
                                .width(190.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(theme.background)
                                .border(0.7.dp, theme.border, RoundedCornerShape(10.dp))
                                .clickable {
                                    vm.applyTemplate(tpl)
                                    onOpenBuilder()
                                }
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(tpl.name, color = theme.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                if (!tpl.isBuiltIn) {
                                    IconButton(onClick = { vm.deleteCustomTemplate(tpl.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete template", tint = Color(0xFFFF6B6B), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                            Text(tpl.description, color = theme.textSecondary, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            ToolBadgeChip(if (tpl.isBuiltIn) "Built-in" else "Custom")
                        }
                    }
                }
            }
        }

        // Saved Projects List
        item(key = "projects_filter") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolTextField(value = searchQuery, onValueChange = { searchQuery = it }, label = "Search saved projects", singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !showArchived,
                        onClick = { showArchived = false },
                        label = { Text("Active (${state.projects.count { !it.isArchived }})", fontSize = 12.sp) }
                    )
                    FilterChip(
                        selected = showArchived,
                        onClick = { showArchived = true },
                        label = { Text("Archived (${state.projects.count { it.isArchived }})", fontSize = 12.sp) }
                    )
                }
            }
        }

        if (filteredProjects.isEmpty()) {
            item(key = "empty_projects") {
                ToolEmptyState(
                    icon = Icons.Default.FolderOpen,
                    title = if (showArchived) "No archived projects" else "No saved projects yet",
                    subtitle = "Save your current changelog project to reopen, duplicate, or archive it anytime."
                )
            }
        } else {
            items(filteredProjects, key = { "proj_${it.id}" }) { proj ->
                val isCurrent = proj.id == state.project.id
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(theme.cardContainerColor())
                        .border(
                            width = if (isCurrent) 1.dp else theme.cardBorderWidth,
                            color = if (isCurrent) theme.accentBorder else theme.border,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable {
                            vm.openProject(proj.id)
                            onOpenBuilder()
                        }
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(proj.projectName, color = theme.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "${proj.resolvedBackupFile().ifBlank { "No backup file" }} • ${proj.entries.size} entries • ${formatToolTimestamp(proj.updatedAtMs)}",
                                color = theme.textSecondary,
                                fontSize = 11.5.sp
                            )
                        }
                        if (isCurrent) ToolBadgeChip("Open")
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        IconButton(onClick = { vm.toggleFavoriteProject(proj.id) }) {
                            Icon(
                                imageVector = if (proj.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = "Favorite project",
                                tint = if (proj.isFavorite) Color(0xFFFFC107) else theme.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = { vm.duplicateProject(proj.id) }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate project", tint = theme.textSecondary, modifier = Modifier.size(17.dp))
                        }
                        IconButton(onClick = { vm.toggleArchiveProject(proj.id) }) {
                            Icon(
                                imageVector = if (proj.isArchived) Icons.Default.Unarchive else Icons.Default.Archive,
                                contentDescription = if (proj.isArchived) "Restore project" else "Archive project",
                                tint = theme.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = { pendingDeleteProject = proj }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete project", tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Database Stats & Integrity
        item(key = "db_integrity") {
            val allOk = state.storageIntegrity.values.all { it }
            ToolSectionCard(
                title = "Storage Integrity & Stats",
                subtitle = if (allOk) "All 10 local JSON stores verified healthy." else "Recovery backup available for damaged store."
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToolBadgeChip("Bundled: ${state.bundledDb?.totalSuggestions ?: 0}")
                    ToolBadgeChip("Categories: ${state.bundledDb?.categories?.size ?: 0}")
                    ToolBadgeChip("Exports: ${state.usageStats.totalExports}")
                    ToolBadgeChip("Copies: ${state.usageStats.totalCopies}")
                }
                Text(
                    "Parser format: ${state.bundledDb?.formatDetected ?: "—"} • Source duplicates flagged: ${state.bundledDb?.duplicateCount ?: 0}",
                    color = theme.textTertiary,
                    fontSize = 11.sp
                )
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showSaveAsDialog) {
        SingleTextPromptDialog(
            title = "Save Project As",
            label = "New project name",
            placeholder = "${state.project.projectName} v2",
            onDismiss = { showSaveAsDialog = false },
            onConfirm = {
                vm.saveProjectAsNewCopy(it)
                showSaveAsDialog = false
            }
        )
    }

    if (showSaveTemplateDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveTemplateDialog = false },
            containerColor = theme.surface,
            title = { Text("Save Current as Template", color = theme.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToolTextField(value = name, onValueChange = { name = it }, label = "Template name", singleLine = true)
                    ToolTextField(value = desc, onValueChange = { desc = it }, label = "Description", singleLine = true)
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    vm.saveCurrentAsTemplate(name, desc)
                    showSaveTemplateDialog = false
                }) { Text("Save", color = theme.accent, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showSaveTemplateDialog = false }) { Text("Cancel", color = theme.textSecondary) }
            }
        )
    }

    pendingDeleteProject?.let { proj ->
        ToolConfirmDialog(
            title = "Delete '${proj.projectName}'?",
            message = "This permanently removes the saved changelog project from local storage.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                vm.deleteProject(proj.id)
                pendingDeleteProject = null
            },
            onDismiss = { pendingDeleteProject = null }
        )
    }
}
