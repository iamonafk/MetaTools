package com.example.ui.screens.backupchangelog

import android.app.DatePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.backupchangelog.BackupChangelogEngine
import com.example.model.BackupChangelogDefaults
import com.example.model.SelectedChangelogEntry
import com.example.ui.screens.tools.ToolBadgeChip
import com.example.ui.screens.tools.ToolConfirmDialog
import com.example.ui.screens.tools.ToolEmptyState
import com.example.ui.screens.tools.ToolPrimaryButton
import com.example.ui.screens.tools.ToolSecondaryButton
import com.example.ui.screens.tools.ToolSectionCard
import com.example.ui.screens.tools.ToolTextField
import com.example.ui.screens.tools.copyToolText
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.BackupChangelogsUiState
import com.example.viewmodel.BackupChangelogsViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun BackupChangelogBuilderTab(
    state: BackupChangelogsUiState,
    vm: BackupChangelogsViewModel,
    onJumpToSuggestions: () -> Unit
) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val project = state.project

    var showHeaderSection by remember { mutableStateOf(true) }
    var showNoteSection by remember { mutableStateOf(true) }
    var showAddCustomEntryDialog by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<SelectedChangelogEntry?>(null) }
    var showFindReplaceDialog by remember { mutableStateOf(false) }
    var showClearAllConfirm by remember { mutableStateOf(false) }
    var pendingClearCategory by remember { mutableStateOf<String?>(null) }
    var showSaveNoteDialog by remember { mutableStateOf(false) }
    var showNoteLibraryDialog by remember { mutableStateOf(false) }
    var showAddAuthorDialog by remember { mutableStateOf(false) }
    var showAddBackupNameDialog by remember { mutableStateOf(false) }
    var showAddCompatDialog by remember { mutableStateOf(false) }

    val grouped = remember(project.entries, project.categoryOrder, project.hiddenCategories) {
        val allGrouped = project.entries.sortedBy { it.order }.groupBy { it.category }
        val orderedKeys = buildList {
            for (c in project.categoryOrder) if (c in allGrouped && c !in this) add(c)
            for (c in allGrouped.keys) if (c !in this) add(c)
        }
        orderedKeys.map { k -> k to (allGrouped[k] ?: emptyList()) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = theme.screenHorizontalPadding, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Quick Info Banner (strictly a changelog builder)
        item(key = "header_card") {
            ToolSectionCard(
                title = "Release Header Details",
                subtitle = "Builds formatted changelogs only — never modifies backup files."
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (project.resolvedBackupFile().isNotBlank()) {
                            "Backup File: ${project.resolvedBackupFile()}"
                        } else {
                            "Set backup name, author, compatibility & date"
                        },
                        color = theme.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { showHeaderSection = !showHeaderSection }) {
                        Icon(
                            imageVector = if (showHeaderSection) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (showHeaderSection) "Collapse header" else "Expand header",
                            tint = theme.textSecondary
                        )
                    }
                }

                AnimatedVisibility(visible = showHeaderSection) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // 1. Backup File Name + Version
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Backup File Name", color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                TextButton(onClick = { showAddBackupNameDialog = true }) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = theme.accent)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Save Preset", color = theme.accent, fontSize = 12.sp)
                                }
                            }
                            ToolTextField(
                                value = project.backupFile,
                                onValueChange = vm::setBackupFile,
                                label = "Backup File",
                                singleLine = true,
                                placeholder = "e.g., Askxtylishh_v1",
                                modifier = Modifier.testTag("input_backup_file")
                            )
                            val allBackupNames = remember(state.presets.customBackupNames, state.presets.favoriteBackupNames) {
                                val base = (BackupChangelogDefaults.PREDEFINED_BACKUP_NAMES + state.presets.customBackupNames).distinct()
                                base.sortedByDescending { it in state.presets.favoriteBackupNames }
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                allBackupNames.forEach { name ->
                                    val selected = project.backupFile == name
                                    val isFav = name in state.presets.favoriteBackupNames
                                    FilterChip(
                                        selected = selected,
                                        onClick = { vm.setBackupFile(name) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (isFav) Icons.Default.Star else Icons.Default.StarBorder,
                                                contentDescription = null,
                                                tint = if (isFav) Color(0xFFFFC107) else theme.textTertiary,
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clickable { vm.toggleFavoriteBackupName(name) }
                                            )
                                        },
                                        label = { Text(name, fontSize = 11.5.sp, maxLines = 1) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = theme.accentContainer,
                                            selectedLabelColor = theme.accent
                                        )
                                    )
                                }
                            }
                            ToolTextField(
                                value = project.backupVersion,
                                onValueChange = vm::setBackupVersion,
                                label = "Optional Version Suffix (won't double-append)",
                                singleLine = true,
                                placeholder = "e.g., v2, v4.1.0, v3F"
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                (BackupChangelogDefaults.PREDEFINED_VERSIONS + state.presets.customVersions).distinct().forEach { ver ->
                                    FilterChip(
                                        selected = project.backupVersion == ver,
                                        onClick = { vm.setBackupVersion(if (project.backupVersion == ver) "" else ver) },
                                        label = { Text(ver, fontSize = 11.5.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = theme.accentContainer,
                                            selectedLabelColor = theme.accent
                                        )
                                    )
                                }
                            }
                            if (project.resolvedBackupFile().isNotBlank()) {
                                Text(
                                    text = "Resolved output: Backup File: ${project.resolvedBackupFile()}",
                                    color = theme.textSecondary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        // 2. Author (Multi-author + copy button)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Author (Multi-Select Supported)", color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { showAddAuthorDialog = true }) {
                                        Text("+ Custom", color = theme.accent, fontSize = 12.sp)
                                    }
                                    IconButton(
                                        onClick = {
                                            val msg = copyToolText(context, "Author", "Author: ${project.resolvedAuthor()}")
                                            vm.recordExport("COPY", "Author")
                                            vm.postStatus(msg)
                                        },
                                        modifier = Modifier.testTag("btn_copy_author")
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy author", tint = theme.accent, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            ToolTextField(
                                value = project.author,
                                onValueChange = vm::setAuthorsManual,
                                label = "Author handle(s), comma-separated",
                                singleLine = true,
                                placeholder = "e.g., @askxtylishh, @iabhii28",
                                modifier = Modifier.testTag("input_author")
                            )
                            val allAuthors = (BackupChangelogDefaults.PREDEFINED_AUTHORS + state.presets.customAuthors).distinct()
                            val activeAuthorSet = project.authors.map { it.lowercase(Locale.ROOT) }.toSet()
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                allAuthors.forEach { handle ->
                                    val selected = handle.lowercase(Locale.ROOT) in activeAuthorSet
                                    FilterChip(
                                        selected = selected,
                                        onClick = { vm.toggleAuthor(handle) },
                                        label = { Text(handle, fontSize = 11.5.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = theme.accentContainer,
                                            selectedLabelColor = theme.accent
                                        )
                                    )
                                }
                            }
                        }

                        // 3. Fixed Channel (Non-editable)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(theme.background)
                                .border(0.8.dp, theme.accentBorder, RoundedCornerShape(10.dp))
                                .padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = "Fixed channel", tint = theme.accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Channel (Fixed)", color = theme.textTertiary, fontSize = 10.5.sp)
                                Text(
                                    text = "Channel: ${BackupChangelogDefaults.FIXED_CHANNEL}",
                                    color = theme.textPrimary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            IconButton(
                                onClick = {
                                    val msg = copyToolText(context, "Channel", "Channel: ${BackupChangelogDefaults.FIXED_CHANNEL}")
                                    vm.recordExport("COPY", "Channel")
                                    vm.postStatus(msg)
                                },
                                modifier = Modifier.testTag("btn_copy_channel")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy channel", tint = theme.accent, modifier = Modifier.size(18.dp))
                            }
                        }

                        // 4. Compatibility
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Compatibility", color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                TextButton(onClick = { showAddCompatDialog = true }) {
                                    Text("+ Preset", color = theme.accent, fontSize = 12.sp)
                                }
                            }
                            ToolTextField(
                                value = project.compatibility,
                                onValueChange = vm::setCompatibility,
                                label = "Instagram Base Version",
                                singleLine = true,
                                placeholder = "e.g., Instagram Base V461+",
                                modifier = Modifier.testTag("input_compatibility")
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                (BackupChangelogDefaults.PREDEFINED_COMPATIBILITIES + state.presets.customCompatibilities).distinct().forEach { compat ->
                                    FilterChip(
                                        selected = project.compatibility == compat,
                                        onClick = { vm.setCompatibility(compat) },
                                        label = { Text(compat.removePrefix("Instagram Base "), fontSize = 11.5.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = theme.accentContainer,
                                            selectedLabelColor = theme.accent
                                        )
                                    )
                                }
                            }
                        }

                        // 5. Release Date
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Release Date", color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ToolTextField(
                                    value = project.releaseDate,
                                    onValueChange = { vm.setReleaseDate(it, markCustom = true) },
                                    label = "Date (${project.dateFormat})",
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("input_release_date")
                                )
                                IconButton(
                                    onClick = {
                                        val cal = Calendar.getInstance()
                                        DatePickerDialog(
                                            context,
                                            { _, year, month, day ->
                                                val chosen = Calendar.getInstance().apply { set(year, month, day) }.time
                                                val formatted = SimpleDateFormat(project.dateFormat, Locale.US).format(chosen)
                                                vm.setReleaseDate(formatted, markCustom = true)
                                            },
                                            cal.get(Calendar.YEAR),
                                            cal.get(Calendar.MONTH),
                                            cal.get(Calendar.DAY_OF_MONTH)
                                        ).show()
                                    },
                                    modifier = Modifier.testTag("btn_pick_date")
                                ) {
                                    Icon(Icons.Default.CalendarToday, contentDescription = "Pick release date", tint = theme.accent)
                                }
                                IconButton(
                                    onClick = vm::resetDateToToday,
                                    modifier = Modifier.testTag("btn_reset_date_today")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Reset date to today", tint = theme.textSecondary)
                                }
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                BackupChangelogDefaults.DATE_FORMATS.forEach { fmt ->
                                    FilterChip(
                                        selected = project.dateFormat == fmt,
                                        onClick = { vm.setDateFormat(fmt) },
                                        label = { Text(fmt, fontSize = 11.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = theme.accentContainer,
                                            selectedLabelColor = theme.accent
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Builder Toolbar
        item(key = "builder_toolbar") {
            ToolSectionCard(
                title = "Selected Changelog (${project.entries.size} entries)",
                subtitle = "Reorder, edit [ N ] numbering, move categories, or clean up formatting."
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ToolPrimaryButton(
                        text = "Browse Suggestions",
                        icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                        onClick = onJumpToSuggestions,
                        modifier = Modifier.testTag("btn_jump_suggestions")
                    )
                    ToolSecondaryButton(
                        text = "Add Custom",
                        icon = Icons.Default.Add,
                        onClick = { showAddCustomEntryDialog = true },
                        modifier = Modifier.testTag("btn_add_custom_entry")
                    )
                    ToolSecondaryButton(
                        text = "Undo",
                        icon = Icons.AutoMirrored.Filled.Undo,
                        enabled = state.canUndo,
                        onClick = vm::undo
                    )
                    ToolSecondaryButton(
                        text = "Redo",
                        icon = Icons.AutoMirrored.Filled.Redo,
                        enabled = state.canRedo,
                        onClick = vm::redo
                    )
                    ToolSecondaryButton(
                        text = "Find & Replace",
                        icon = Icons.Default.FindReplace,
                        enabled = project.entries.isNotEmpty(),
                        onClick = { showFindReplaceDialog = true }
                    )
                    ToolSecondaryButton(
                        text = "Clean Spaces",
                        icon = Icons.Default.CleaningServices,
                        enabled = project.entries.isNotEmpty(),
                        onClick = vm::cleanupAllWhitespace
                    )
                    ToolSecondaryButton(
                        text = "Capitalize",
                        icon = Icons.Default.AutoAwesome,
                        enabled = project.entries.isNotEmpty(),
                        onClick = vm::capitalizeAllTitles
                    )
                    ToolSecondaryButton(
                        text = "Clear All",
                        icon = Icons.Default.DeleteSweep,
                        enabled = project.entries.isNotEmpty(),
                        onClick = { showClearAllConfirm = true }
                    )
                }
            }
        }

        if (grouped.isEmpty()) {
            item(key = "empty_builder") {
                ToolEmptyState(
                    icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                    title = "No changelog entries yet",
                    subtitle = "Open the Suggestions tab to pick from ${state.bundledDb?.totalSuggestions ?: 0} ready-made items or tap Add Custom."
                )
            }
        } else {
            items(grouped, key = { "cat_${it.first}" }) { (catName, entries) ->
                val isHidden = catName in project.hiddenCategories
                val catIndex = grouped.indexOfFirst { it.first == catName }
                ToolSectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "—> $catName",
                                color = if (isHidden) theme.textTertiary else theme.accent,
                                fontFamily = theme.fontHeading,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${entries.size} item${if (entries.size == 1) "" else "s"}" + if (isHidden) " • Hidden from export" else "",
                                color = theme.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                        IconButton(onClick = { vm.moveCategoryOrder(catName, true) }, enabled = catIndex > 0) {
                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move category up", tint = if (catIndex > 0) theme.textPrimary else theme.textTertiary)
                        }
                        IconButton(onClick = { vm.moveCategoryOrder(catName, false) }, enabled = catIndex < grouped.lastIndex) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move category down", tint = if (catIndex < grouped.lastIndex) theme.textPrimary else theme.textTertiary)
                        }
                        IconButton(onClick = { vm.toggleCategoryVisibility(catName) }) {
                            Icon(
                                imageVector = if (isHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (isHidden) "Show category in export" else "Hide category from export",
                                tint = if (isHidden) theme.textTertiary else theme.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = { pendingClearCategory = catName }) {
                            Icon(Icons.Default.Delete, contentDescription = "Clear category", tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp))
                        }
                    }

                    entries.forEachIndexed { idx, entry ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(theme.background)
                                .border(0.6.dp, theme.border, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ToolBadgeChip("[ ${entry.bracketNumber} ]")
                                Text(
                                    text = entry.title,
                                    color = theme.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (entry.description.isNotBlank()) {
                                Text(
                                    text = entry.description,
                                    color = theme.textSecondary,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (entry.description.isNotBlank()) {
                                    Text(
                                        text = "${entry.description.length} chars",
                                        color = theme.textTertiary,
                                        fontSize = 10.5.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                                IconButton(onClick = { vm.moveEntryOrder(entry.id, true) }, enabled = idx > 0) {
                                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move up", tint = if (idx > 0) theme.textSecondary else theme.textTertiary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { vm.moveEntryOrder(entry.id, false) }, enabled = idx < entries.lastIndex) {
                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move down", tint = if (idx < entries.lastIndex) theme.textSecondary else theme.textTertiary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { editingEntry = entry }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit entry", tint = theme.accent, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { vm.duplicateEntry(entry.id) }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate entry", tint = theme.textSecondary, modifier = Modifier.size(17.dp))
                                }
                                IconButton(onClick = { vm.deleteEntry(entry.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove entry", tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Note Section
        item(key = "note_card") {
            ToolSectionCard(
                title = "Note Section",
                subtitle = "${project.note.length} characters • Included at the bottom of your changelog."
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { showNoteLibraryDialog = true }) {
                            Text("Library (${state.savedNotes.size})", color = theme.accent, fontSize = 12.sp)
                        }
                        TextButton(onClick = { showSaveNoteDialog = true }, enabled = project.note.isNotBlank()) {
                            Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(15.dp), tint = theme.accent)
                            Spacer(Modifier.width(4.dp))
                            Text("Save Note", color = theme.accent, fontSize = 12.sp)
                        }
                    }
                    Row {
                        IconButton(
                            onClick = {
                                val msg = copyToolText(context, "Note", "Note:\n${project.note.trim()}")
                                vm.recordExport("COPY", "Note")
                                vm.postStatus(msg)
                            },
                            enabled = project.note.isNotBlank()
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy note", tint = theme.accent, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { showNoteSection = !showNoteSection }) {
                            Icon(
                                imageVector = if (showNoteSection) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "Toggle note",
                                tint = theme.textSecondary
                            )
                        }
                    }
                }
                AnimatedVisibility(visible = showNoteSection) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToolTextField(
                            value = project.note,
                            onValueChange = vm::setNote,
                            label = "Release Note",
                            minLines = 3,
                            maxLines = 8,
                            placeholder = "Write a concise summary for users of this backup…",
                            modifier = Modifier.testTag("input_note")
                        )
                        Text("Category-aware draft suggestions:", color = theme.textTertiary, fontSize = 11.sp)
                        val noteDrafts = remember(project.entries, project.compatibility, project.hiddenCategories) {
                            BackupChangelogEngine.generateNoteSuggestions(project)
                        }
                        noteDrafts.forEach { draft ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(theme.background)
                                    .border(0.6.dp, theme.border, RoundedCornerShape(8.dp))
                                    .clickable { vm.setNote(draft) }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(draft, color = theme.textSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                Spacer(Modifier.width(6.dp))
                                Text("Use", color = theme.accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    // --- Dialogs ---

    if (showAddCustomEntryDialog) {
        EntryEditorDialog(
            title = "Add Custom Changelog Entry",
            initialCategory = state.selectedCategoryName ?: "OTHER",
            initialTitle = "",
            initialDescription = "",
            initialBracketNumber = 1,
            categories = state.unifiedCategories.map { it.name },
            onDismiss = { showAddCustomEntryDialog = false },
            onConfirm = { cat, t, d, n ->
                vm.addCustomEntryDirectly(cat, t, d, n)
                showAddCustomEntryDialog = false
            }
        )
    }

    editingEntry?.let { target ->
        EntryEditorDialog(
            title = "Edit Entry",
            initialCategory = target.category,
            initialTitle = target.title,
            initialDescription = target.description,
            initialBracketNumber = target.bracketNumber,
            categories = state.unifiedCategories.map { it.name },
            onDismiss = { editingEntry = null },
            onConfirm = { cat, t, d, n ->
                vm.updateEntry(target.id, t, d, n, cat)
                editingEntry = null
            }
        )
    }

    if (showFindReplaceDialog) {
        var findTxt by remember { mutableStateOf("") }
        var replaceTxt by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showFindReplaceDialog = false },
            containerColor = theme.surface,
            title = { Text("Find & Replace", color = theme.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToolTextField(value = findTxt, onValueChange = { findTxt = it }, label = "Find", singleLine = true)
                    ToolTextField(value = replaceTxt, onValueChange = { replaceTxt = it }, label = "Replace with", singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.runFindAndReplace(findTxt, replaceTxt)
                    showFindReplaceDialog = false
                }) { Text("Replace All", color = theme.accent, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showFindReplaceDialog = false }) { Text("Cancel", color = theme.textSecondary) }
            }
        )
    }

    if (showClearAllConfirm) {
        ToolConfirmDialog(
            title = "Clear All Entries?",
            message = "This removes all selected entries from the current changelog project. Your suggestion database remains untouched.",
            confirmLabel = "Clear All",
            destructive = true,
            onConfirm = {
                vm.clearAllEntries()
                showClearAllConfirm = false
            },
            onDismiss = { showClearAllConfirm = false }
        )
    }

    pendingClearCategory?.let { cat ->
        ToolConfirmDialog(
            title = "Clear $cat?",
            message = "Remove all selected entries inside '$cat'? Suggestions stay in the library.",
            confirmLabel = "Clear",
            destructive = true,
            onConfirm = {
                vm.clearCategory(cat)
                pendingClearCategory = null
            },
            onDismiss = { pendingClearCategory = null }
        )
    }

    if (showSaveNoteDialog) {
        var noteTitle by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveNoteDialog = false },
            containerColor = theme.surface,
            title = { Text("Save Note to Library", color = theme.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                ToolTextField(value = noteTitle, onValueChange = { noteTitle = it }, label = "Note title", singleLine = true, placeholder = "e.g., Standard Release Note")
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.saveNoteToLibrary(noteTitle, project.note)
                    showSaveNoteDialog = false
                }) { Text("Save", color = theme.accent, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showSaveNoteDialog = false }) { Text("Cancel", color = theme.textSecondary) }
            }
        )
    }

    if (showNoteLibraryDialog) {
        AlertDialog(
            onDismissRequest = { showNoteLibraryDialog = false },
            containerColor = theme.surface,
            title = { Text("Saved Notes Library", color = theme.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                if (state.savedNotes.isEmpty()) {
                    Text("No saved notes yet.", color = theme.textSecondary, fontSize = 13.sp)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.savedNotes.forEach { n ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(theme.background)
                                    .clickable {
                                        vm.setNote(n.body)
                                        showNoteLibraryDialog = false
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(n.title, color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Text(n.body, color = theme.textSecondary, fontSize = 11.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { vm.deleteSavedNote(n.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete note", tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNoteLibraryDialog = false }) { Text("Close", color = theme.accent) }
            }
        )
    }

    if (showAddBackupNameDialog) {
        SingleTextPromptDialog(
            title = "Save Custom Backup Name",
            label = "Backup file name",
            placeholder = "e.g., MyCustom_v1",
            onDismiss = { showAddBackupNameDialog = false },
            onConfirm = {
                vm.saveCustomBackupName(it)
                vm.setBackupFile(it)
                showAddBackupNameDialog = false
            }
        )
    }

    if (showAddAuthorDialog) {
        SingleTextPromptDialog(
            title = "Save Custom Author",
            label = "Author handle",
            placeholder = "e.g., @yourhandle",
            onDismiss = { showAddAuthorDialog = false },
            onConfirm = {
                vm.saveCustomAuthor(it)
                vm.toggleAuthor(it)
                showAddAuthorDialog = false
            }
        )
    }

    if (showAddCompatDialog) {
        SingleTextPromptDialog(
            title = "Save Compatibility Preset",
            label = "Compatibility text",
            placeholder = "e.g., Instagram Base V462+ / Alpha",
            onDismiss = { showAddCompatDialog = false },
            onConfirm = {
                vm.saveCustomCompatibility(it)
                vm.setCompatibility(it)
                showAddCompatDialog = false
            }
        )
    }
}

@Composable
private fun EntryEditorDialog(
    title: String,
    initialCategory: String,
    initialTitle: String,
    initialDescription: String,
    initialBracketNumber: Int,
    categories: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (category: String, title: String, desc: String, bracketNum: Int) -> Unit
) {
    val theme = LocalMetaTheme.current
    var cat by remember { mutableStateOf(initialCategory) }
    var entryTitle by remember { mutableStateOf(initialTitle) }
    var entryDesc by remember { mutableStateOf(initialDescription) }
    var bracketStr by remember { mutableStateOf(initialBracketNumber.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = theme.surface,
        title = { Text(title, color = theme.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolTextField(value = cat, onValueChange = { cat = it }, label = "Category", singleLine = true)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.take(16).forEach { c ->
                        FilterChip(
                            selected = cat == c,
                            onClick = { cat = c },
                            label = { Text(c, fontSize = 10.5.sp, maxLines = 1) }
                        )
                    }
                }
                ToolTextField(value = entryTitle, onValueChange = { entryTitle = it }, label = "Entry Title", singleLine = true)
                ToolTextField(value = entryDesc, onValueChange = { entryDesc = it }, label = "Description (optional)", minLines = 2, maxLines = 5)
                OutlinedTextField(
                    value = bracketStr,
                    onValueChange = { s -> bracketStr = s.filter { it.isDigit() }.take(3) },
                    label = { Text("Bracket Number [ N ]", fontSize = 12.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = entryTitle.isNotBlank(),
                onClick = { onConfirm(cat, entryTitle, entryDesc, bracketStr.toIntOrNull()?.coerceAtLeast(1) ?: 1) }
            ) {
                Text("Save", color = theme.accent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = theme.textSecondary) }
        }
    )
}

@Composable
fun SingleTextPromptDialog(
    title: String,
    label: String,
    placeholder: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val theme = LocalMetaTheme.current
    var value by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = theme.surface,
        title = { Text(title, color = theme.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            ToolTextField(value = value, onValueChange = { value = it }, label = label, singleLine = true, placeholder = placeholder)
        },
        confirmButton = {
            TextButton(
                enabled = value.isNotBlank(),
                onClick = { onConfirm(value.trim()) }
            ) {
                Text("Save", color = theme.accent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = theme.textSecondary) }
        }
    )
}
