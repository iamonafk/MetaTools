package com.example.ui.screens.backupchangelog

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAddCheck
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewStream
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.backupchangelog.BackupChangelogEngine
import com.example.model.ChangelogFilterStatus
import com.example.model.ChangelogSearchScope
import com.example.model.BackupChangelogSortMode
import com.example.model.ChangelogSuggestion
import com.example.ui.screens.tools.ToolBadgeChip
import com.example.ui.screens.tools.ToolConfirmDialog
import com.example.ui.screens.tools.ToolEmptyState
import com.example.ui.screens.tools.ToolSecondaryButton
import com.example.ui.screens.tools.ToolSectionCard
import com.example.ui.screens.tools.ToolTextField
import com.example.ui.screens.tools.copyToolText
import com.example.ui.screens.tools.readUriTextSafe
import com.example.ui.screens.tools.writeUriTextSafe
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.BackupChangelogsUiState
import com.example.viewmodel.BackupChangelogsViewModel
import java.util.Locale

@Composable
fun BackupChangelogSuggestionsTab(
    state: BackupChangelogsUiState,
    vm: BackupChangelogsViewModel
) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val filter = state.searchFilter
    val selectedCategory = state.selectedCategoryName

    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var showAddSuggestionDialog by remember { mutableStateOf(false) }
    var editingSuggestion by remember { mutableStateOf<ChangelogSuggestion?>(null) }
    var showRestoreConfirm by remember { mutableStateOf(false) }
    var hideEmptyMetaCategories by remember { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            readUriTextSafe(context, uri)
                .onSuccess { vm.importCustomSuggestions(it) }
                .onFailure { vm.postError("Import failed: ${it.message}") }
        }
    }

    val exportCustomLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            writeUriTextSafe(context, uri, vm.exportCustomSuggestionsJson())
                .onSuccess { vm.postStatus("Exported custom suggestions database.") }
                .onFailure { vm.postError("Export failed: ${it.message}") }
        }
    }

    val showSearchResults = filter.query.isNotBlank() ||
        filter.status != ChangelogFilterStatus.ALL ||
        selectedCategory != null

    val filteredSuggestions = remember(
        state.unifiedCategories, filter, state.addedTitlesNorm,
        state.favoriteIds, state.usageStats.suggestionUseCounts, selectedCategory
    ) {
        if (!showSearchResults) emptyList()
        else BackupChangelogEngine.searchAndFilterSuggestions(
            categories = state.unifiedCategories,
            filter = filter,
            addedTitlesNorm = state.addedTitlesNorm,
            favoriteIds = state.favoriteIds,
            usageCounts = state.usageStats.suggestionUseCounts,
            onlyCategory = selectedCategory
        )
    }

    val visibleCategories = remember(state.unifiedCategories, hideEmptyMetaCategories) {
        if (hideEmptyMetaCategories) state.unifiedCategories.filter { it.suggestions.isNotEmpty() || it.isCustom }
        else state.unifiedCategories
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = theme.screenHorizontalPadding, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Global Search & Filter Bar
        item(key = "search_bar_card") {
            ToolSectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ToolTextField(
                        value = filter.query,
                        onValueChange = { q -> vm.updateSearchFilter { it.copy(query = q) } },
                        label = if (selectedCategory != null) "Search in $selectedCategory" else "Global search across all categories",
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("input_suggestion_search")
                    )
                    if (filter.query.isNotBlank()) {
                        IconButton(onClick = {
                            vm.commitSearchToHistory(filter.query)
                            vm.updateSearchFilter { it.copy(query = "") }
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search", tint = theme.textSecondary)
                        }
                    }
                    IconButton(onClick = {
                        vm.updateSearchFilter { it.copy(compactView = !it.compactView) }
                    }) {
                        Icon(
                            imageVector = if (filter.compactView) Icons.Default.ViewStream else Icons.Default.ViewAgenda,
                            contentDescription = "Toggle compact view",
                            tint = theme.accent
                        )
                    }
                }

                // Scope & Status Chips
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ChangelogSearchScope.entries.forEach { scope ->
                        FilterChip(
                            selected = filter.scope == scope,
                            onClick = { vm.updateSearchFilter { it.copy(scope = scope) } },
                            label = { Text(scope.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = theme.accentContainer,
                                selectedLabelColor = theme.accent
                            )
                        )
                    }
                    FilterChip(
                        selected = filter.exactPhrase,
                        onClick = { vm.updateSearchFilter { it.copy(exactPhrase = !it.exactPhrase) } },
                        label = { Text("Exact Phrase", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = theme.accentContainer,
                            selectedLabelColor = theme.accent
                        )
                    )
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ChangelogFilterStatus.entries.forEach { status ->
                        FilterChip(
                            selected = filter.status == status,
                            onClick = { vm.updateSearchFilter { it.copy(status = status) } },
                            label = { Text(status.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = theme.accentContainer,
                                selectedLabelColor = theme.accent
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BackupChangelogSortMode.entries.forEach { mode ->
                        FilterChip(
                            selected = filter.sortMode == mode,
                            onClick = { vm.updateSearchFilter { it.copy(sortMode = mode) } },
                            label = { Text("Sort: ${mode.label}", fontSize = 10.5.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = theme.accentContainer,
                                selectedLabelColor = theme.accent
                            )
                        )
                    }
                }

                // Recent Searches
                if (filter.query.isBlank() && state.searchHistory.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Recent:", color = theme.textTertiary, fontSize = 11.sp)
                        state.searchHistory.take(8).forEach { hist ->
                            FilterChip(
                                selected = false,
                                onClick = { vm.updateSearchFilter { it.copy(query = hist) } },
                                label = { Text(hist, fontSize = 11.sp) }
                            )
                        }
                        TextButton(onClick = vm::clearSearchHistory) {
                            Text("Clear", color = theme.textTertiary, fontSize = 11.sp)
                        }
                    }
                }

                // Database Management Strip
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ToolSecondaryButton(
                        text = "New Suggestion",
                        icon = Icons.Default.Add,
                        onClick = { showAddSuggestionDialog = true }
                    )
                    ToolSecondaryButton(
                        text = "New Category",
                        icon = Icons.Default.Folder,
                        onClick = { showAddCategoryDialog = true }
                    )
                    ToolSecondaryButton(
                        text = "Import DB",
                        icon = Icons.Default.Upload,
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
                    )
                    ToolSecondaryButton(
                        text = "Export Custom",
                        icon = Icons.Default.Download,
                        enabled = state.customSuggestions.isNotEmpty(),
                        onClick = { exportCustomLauncher.launch("metatools_custom_suggestions.json") }
                    )
                    ToolSecondaryButton(
                        text = "Restore Defaults",
                        icon = Icons.Default.Restore,
                        onClick = { showRestoreConfirm = true }
                    )
                }
            }
        }

        // Active Category Header + Bulk Add
        if (selectedCategory != null) {
            item(key = "active_cat_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(theme.surface)
                        .border(0.8.dp, theme.accentBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { vm.selectCategory(null) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "All categories", tint = theme.textPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(selectedCategory, color = theme.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${filteredSuggestions.size} suggestion${if (filteredSuggestions.size == 1) "" else "s"}", color = theme.textSecondary, fontSize = 11.5.sp)
                    }
                    if (filteredSuggestions.isNotEmpty()) {
                        TextButton(onClick = { vm.addBulkSuggestions(filteredSuggestions) }) {
                            Icon(Icons.AutoMirrored.Filled.PlaylistAddCheck, contentDescription = null, tint = theme.accent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add All", color = theme.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (!showSearchResults) {
            // Category Directory Overview
            item(key = "cat_stats") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${visibleCategories.size} Categories • ${state.bundledDb?.totalSuggestions ?: 0} bundled + ${state.customSuggestions.size} custom",
                        color = theme.textSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    FilterChip(
                        selected = hideEmptyMetaCategories,
                        onClick = { hideEmptyMetaCategories = !hideEmptyMetaCategories },
                        label = { Text("Populated Only", fontSize = 10.5.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = theme.accentContainer,
                            selectedLabelColor = theme.accent
                        )
                    )
                }
            }

            if (state.presets.recentCategories.isNotEmpty()) {
                item(key = "recent_cats") {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Recent:", color = theme.textTertiary, fontSize = 11.sp)
                        state.presets.recentCategories.forEach { cat ->
                            FilterChip(
                                selected = false,
                                onClick = { vm.selectCategory(cat) },
                                label = { Text(cat, fontSize = 11.sp, maxLines = 1) }
                            )
                        }
                    }
                }
            }

            items(visibleCategories, key = { "dir_${it.name}" }) { group ->
                val addedInCat = state.project.entries.count { it.category.equals(group.name, ignoreCase = true) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(theme.cardContainerColor())
                        .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(12.dp))
                        .clickable { vm.selectCategory(group.name) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = null,
                        tint = if (group.suggestions.isNotEmpty()) theme.accent else theme.textTertiary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = group.name,
                            color = theme.textPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = buildString {
                            append("${group.suggestions.size} suggestions")
                            if (group.isCustom) append(" • Custom")
                            else if (!group.isBundled) append(" • MetaConfig")
                        }
                        Text(meta, color = theme.textSecondary, fontSize = 11.5.sp)
                    }
                    if (addedInCat > 0) {
                        ToolBadgeChip("$addedInCat added")
                        Spacer(Modifier.width(6.dp))
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = "Open category", tint = theme.textTertiary)
                }
            }
        } else {
            if (filteredSuggestions.isEmpty()) {
                item(key = "no_suggestions") {
                    ToolEmptyState(
                        icon = Icons.Default.Search,
                        title = "No matching suggestions",
                        subtitle = if (selectedCategory != null && filter.query.isBlank()) {
                            "This category is ready for your own custom entries. Tap 'New Suggestion' above to add one."
                        } else {
                            "Try fewer search tokens, switch scope to All, or clear filters."
                        }
                    )
                }
            } else {
                items(filteredSuggestions, key = { "sug_${it.id}_${it.category}" }) { suggestion ->
                    val isAdded = suggestion.title.trim().lowercase(Locale.ROOT) in state.addedTitlesNorm
                    val isFav = suggestion.id in state.favoriteIds
                    SuggestionRowCard(
                        suggestion = suggestion,
                        query = filter.query,
                        isAdded = isAdded,
                        isFavorite = isFav,
                        compact = filter.compactView,
                        onAdd = {
                            if (filter.query.isNotBlank()) vm.commitSearchToHistory(filter.query)
                            vm.addSuggestionToChangelog(suggestion)
                        },
                        onToggleFavorite = { vm.toggleFavoriteSuggestion(suggestion.id) },
                        onCopy = {
                            val msg = copyToolText(context, "Suggestion", suggestion.title)
                            vm.recordExport("COPY", "Suggestion")
                            vm.postStatus(msg)
                        },
                        onEdit = if (suggestion.isCustom) { { editingSuggestion = suggestion } } else null,
                        onDelete = if (suggestion.isCustom) { { vm.deleteCustomSuggestion(suggestion.id) } } else null
                    )
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAddCategoryDialog) {
        SingleTextPromptDialog(
            title = "Create Custom Category",
            label = "Category name",
            placeholder = "e.g., CUSTOM TWEAKS",
            onDismiss = { showAddCategoryDialog = false },
            onConfirm = {
                vm.addCustomCategory(it)
                showAddCategoryDialog = false
            }
        )
    }

    if (showAddSuggestionDialog) {
        CustomSuggestionDialog(
            title = "Add Custom Suggestion",
            initialCategory = selectedCategory ?: "OTHER",
            initialTitle = "",
            initialDescription = "",
            onDismiss = { showAddSuggestionDialog = false },
            onConfirm = { cat, t, d ->
                vm.addCustomSuggestion(cat, t, d)
                showAddSuggestionDialog = false
            }
        )
    }

    editingSuggestion?.let { sug ->
        CustomSuggestionDialog(
            title = "Edit Custom Suggestion",
            initialCategory = sug.category,
            initialTitle = sug.title,
            initialDescription = sug.description,
            onDismiss = { editingSuggestion = null },
            onConfirm = { cat, t, d ->
                vm.updateCustomSuggestion(sug.id, t, d, cat)
                editingSuggestion = null
            }
        )
    }

    if (showRestoreConfirm) {
        ToolConfirmDialog(
            title = "Restore Default Database?",
            message = "This clears custom suggestions, custom categories, favorites, and preset overrides while keeping your saved changelog projects intact.",
            confirmLabel = "Restore",
            destructive = true,
            onConfirm = {
                vm.restoreDefaultSuggestionsAndPreferences()
                showRestoreConfirm = false
            },
            onDismiss = { showRestoreConfirm = false }
        )
    }
}

@Composable
private fun SuggestionRowCard(
    suggestion: ChangelogSuggestion,
    query: String,
    isAdded: Boolean,
    isFavorite: Boolean,
    compact: Boolean,
    onAdd: () -> Unit,
    onToggleFavorite: () -> Unit,
    onCopy: () -> Unit,
    onEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?
) {
    val theme = LocalMetaTheme.current
    val highlightedTitle = remember(suggestion.title, query) {
        buildAnnotatedString {
            val q = query.trim()
            if (q.isEmpty()) {
                append(suggestion.title)
            } else {
                val idx = suggestion.title.lowercase(Locale.ROOT).indexOf(q.lowercase(Locale.ROOT))
                if (idx >= 0) {
                    append(suggestion.title.substring(0, idx))
                    withStyle(SpanStyle(color = theme.accent, fontWeight = FontWeight.Bold)) {
                        append(suggestion.title.substring(idx, idx + q.length))
                    }
                    append(suggestion.title.substring(idx + q.length))
                } else {
                    append(suggestion.title)
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(theme.cardContainerColor())
            .border(
                width = if (isAdded) 1.dp else theme.cardBorderWidth,
                color = if (isAdded) theme.accentBorder else theme.border,
                shape = RoundedCornerShape(11.dp)
            )
            .padding(horizontal = 12.dp, vertical = if (compact) 8.dp else 10.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = highlightedTitle,
                    color = theme.textPrimary,
                    fontSize = if (compact) 12.5.sp else 13.5.sp,
                    fontWeight = FontWeight.Medium
                )
                if (!compact) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(suggestion.category, color = theme.textTertiary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (suggestion.isCustom) ToolBadgeChip("Custom")
                        if (suggestion.isDuplicateInSource) ToolBadgeChip("Source Dup", Color(0xFFFFB74D))
                    }
                }
                if (!compact && suggestion.description.isNotBlank()) {
                    Text(suggestion.description, color = theme.textSecondary, fontSize = 12.sp, lineHeight = 16.sp)
                }
            }
            Button(
                onClick = onAdd,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isAdded) theme.accentContainer else theme.accent,
                    contentColor = if (isAdded) theme.accent else Color.Black
                ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.testTag("btn_add_suggestion_${suggestion.id}")
            ) {
                Icon(
                    imageVector = if (isAdded) Icons.Default.Check else Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(if (isAdded) "Added" else "Add", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        if (!compact) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = if (isFavorite) "Remove favorite" else "Add favorite",
                        tint = if (isFavorite) Color(0xFFFFC107) else theme.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onCopy) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy suggestion", tint = theme.textSecondary, modifier = Modifier.size(17.dp))
                }
                if (onEdit != null) {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit custom suggestion", tint = theme.accent, modifier = Modifier.size(17.dp))
                    }
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete custom suggestion", tint = Color(0xFFFF6B6B), modifier = Modifier.size(17.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomSuggestionDialog(
    title: String,
    initialCategory: String,
    initialTitle: String,
    initialDescription: String,
    onDismiss: () -> Unit,
    onConfirm: (category: String, title: String, desc: String) -> Unit
) {
    val theme = LocalMetaTheme.current
    var cat by remember { mutableStateOf(initialCategory) }
    var sugTitle by remember { mutableStateOf(initialTitle) }
    var sugDesc by remember { mutableStateOf(initialDescription) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = theme.surface,
        title = { Text(title, color = theme.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolTextField(value = cat, onValueChange = { cat = it }, label = "Category", singleLine = true)
                ToolTextField(value = sugTitle, onValueChange = { sugTitle = it }, label = "Suggestion Title", singleLine = true)
                ToolTextField(value = sugDesc, onValueChange = { sugDesc = it }, label = "Description (optional)", minLines = 2, maxLines = 4)
            }
        },
        confirmButton = {
            TextButton(
                enabled = sugTitle.isNotBlank(),
                onClick = { onConfirm(cat, sugTitle, sugDesc) }
            ) {
                Text("Save", color = theme.accent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = theme.textSecondary) }
        }
    )
}
