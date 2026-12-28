package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.backupchangelog.BackupChangelogEngine
import com.example.data.backupchangelog.BackupChangelogParser
import com.example.data.backupchangelog.BackupChangelogStore
import com.example.model.BackupChangelogDefaults
import com.example.model.BackupChangelogPresets
import com.example.model.BackupChangelogProject
import com.example.model.BackupChangelogSnapshot
import com.example.model.BackupChangelogTemplate
import com.example.model.BackupChangelogUsageStats
import com.example.model.ChangelogCategoryGroup
import com.example.model.ChangelogExportOptions
import com.example.model.ChangelogExportRecord
import com.example.model.ChangelogSearchFilter
import com.example.model.ChangelogSuggestion
import com.example.model.ParsedChangelogDatabase
import com.example.model.SavedNoteEntry
import com.example.model.SelectedChangelogEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

data class BackupChangelogsUiState(
    val isLoading: Boolean = true,
    val bundledDb: ParsedChangelogDatabase? = null,
    val unifiedCategories: List<ChangelogCategoryGroup> = emptyList(),
    val project: BackupChangelogProject = BackupChangelogProject(),
    val isDirty: Boolean = false,
    val projects: List<BackupChangelogProject> = emptyList(),
    val customTemplates: List<BackupChangelogTemplate> = emptyList(),
    val customSuggestions: List<ChangelogSuggestion> = emptyList(),
    val customCategories: List<String> = emptyList(),
    val favoriteIds: Set<String> = emptySet(),
    val presets: BackupChangelogPresets = BackupChangelogPresets(),
    val savedNotes: List<SavedNoteEntry> = emptyList(),
    val exportHistory: List<ChangelogExportRecord> = emptyList(),
    val searchHistory: List<String> = emptyList(),
    val usageStats: BackupChangelogUsageStats = BackupChangelogUsageStats(),
    val searchFilter: ChangelogSearchFilter = ChangelogSearchFilter(),
    val selectedCategoryName: String? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val storageIntegrity: Map<String, Boolean> = emptyMap()
) {
    val allTemplates: List<BackupChangelogTemplate>
        get() = BackupChangelogEngine.builtInTemplates() + customTemplates

    val addedTitlesNorm: Set<String>
        get() = project.entries.map { it.title.trim().lowercase(Locale.ROOT) }.toSet()
}

class BackupChangelogsViewModel(application: Application) : AndroidViewModel(application) {

    private val store = BackupChangelogStore(application.applicationContext)
    private val undoStack = ArrayDeque<BackupChangelogSnapshot>()
    private val redoStack = ArrayDeque<BackupChangelogSnapshot>()

    private val _state = MutableStateFlow(BackupChangelogsUiState())
    val state: StateFlow<BackupChangelogsUiState> = _state.asStateFlow()

    init {
        loadAll()
    }

    private fun loadAll() {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                val bundled = BackupChangelogParser.loadBundledDatabase(getApplication())
                val projects = store.loadProjects()
                val customTemplates = store.loadCustomTemplates()
                val customSuggestions = store.loadCustomSuggestions()
                val customCategories = store.loadCustomCategories()
                val favorites = store.loadFavoriteIds()
                val presets = store.loadPresets()
                val notes = store.loadNotes()
                val exports = store.loadExportHistory()
                val searches = store.loadSearchHistory()
                val stats = store.loadUsageStats()
                val integrity = store.checkIntegrity()

                val activeProject = projects.firstOrNull { it.id == stats.lastOpenedProjectId && !it.isArchived }
                    ?: projects.firstOrNull { !it.isArchived }
                    ?: BackupChangelogProject(
                        projectName = "Release Changelog",
                        backupFile = "",
                        author = presets.defaultAuthor,
                        authors = presets.defaultAuthor.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                        compatibility = presets.defaultCompatibility,
                        dateFormat = presets.defaultDateFormat,
                        releaseDate = BackupChangelogDefaults.currentDateFormatted(presets.defaultDateFormat)
                    )

                val unified = BackupChangelogParser.buildUnifiedCategories(
                    bundled = bundled,
                    customSuggestions = customSuggestions,
                    customCategories = customCategories
                )

                BackupChangelogsUiState(
                    isLoading = false,
                    bundledDb = bundled,
                    unifiedCategories = unified,
                    project = activeProject,
                    projects = projects,
                    customTemplates = customTemplates,
                    customSuggestions = customSuggestions,
                    customCategories = customCategories,
                    favoriteIds = favorites,
                    presets = presets,
                    savedNotes = notes,
                    exportHistory = exports,
                    searchHistory = searches,
                    usageStats = stats,
                    storageIntegrity = integrity
                )
            }
            _state.value = loaded
        }
    }

    private fun mutateProject(label: String, recordUndo: Boolean = true, transform: (BackupChangelogProject) -> BackupChangelogProject) {
        val current = _state.value.project
        if (recordUndo) {
            undoStack.addLast(BackupChangelogSnapshot(current, label))
            if (undoStack.size > 40) undoStack.removeFirst()
            redoStack.clear()
        }
        val updated = transform(current).copy(
            channel = BackupChangelogDefaults.FIXED_CHANNEL,
            updatedAtMs = System.currentTimeMillis()
        )
        _state.update {
            it.copy(
                project = updated,
                isDirty = true,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        if (_state.value.presets.autoSaveEnabled) {
            persistCurrentProjectSilently(updated)
        }
    }

    private fun persistCurrentProjectSilently(project: BackupChangelogProject) {
        val currentList = _state.value.projects.toMutableList()
        val idx = currentList.indexOfFirst { it.id == project.id }
        if (idx >= 0) {
            currentList[idx] = project
        } else {
            currentList.add(0, project)
        }
        _state.update {
            it.copy(
                projects = currentList,
                usageStats = it.usageStats.copy(lastOpenedProjectId = project.id)
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            store.saveProjects(currentList)
            store.saveUsageStats(_state.value.usageStats)
        }
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(BackupChangelogSnapshot(_state.value.project, prev.label))
        _state.update {
            it.copy(
                project = prev.project,
                isDirty = true,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                statusMessage = "Undid: ${prev.label}"
            )
        }
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(BackupChangelogSnapshot(_state.value.project, next.label))
        _state.update {
            it.copy(
                project = next.project,
                isDirty = true,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                statusMessage = "Redid: ${next.label}"
            )
        }
    }

    fun clearMessages() {
        _state.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun postStatus(msg: String) {
        _state.update { it.copy(statusMessage = msg, errorMessage = null) }
    }

    fun postError(msg: String) {
        _state.update { it.copy(errorMessage = msg, statusMessage = null) }
    }

    // --- Header Field Actions ---

    fun setProjectName(name: String) = mutateProject("Rename project") { it.copy(projectName = name) }

    fun setBackupFile(name: String) {
        mutateProject("Backup File") { it.copy(backupFile = name) }
        val trimmed = name.trim()
        if (trimmed.isNotEmpty()) {
            updatePresets { p ->
                val rec = (listOf(trimmed) + p.recentBackupNames.filterNot { it.equals(trimmed, true) }).take(10)
                p.copy(recentBackupNames = rec)
            }
        }
    }

    fun setBackupVersion(ver: String) = mutateProject("Backup Version") { it.copy(backupVersion = ver) }

    fun saveCustomBackupName(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val existing = (BackupChangelogDefaults.PREDEFINED_BACKUP_NAMES + _state.value.presets.customBackupNames)
        if (existing.any { it.equals(trimmed, ignoreCase = true) }) {
            postStatus("'$trimmed' is already in Backup File suggestions.")
            return
        }
        updatePresets { it.copy(customBackupNames = it.customBackupNames + trimmed) }
        postStatus("Saved custom backup name '$trimmed'.")
    }

    fun deleteCustomBackupName(name: String) {
        updatePresets { it.copy(customBackupNames = it.customBackupNames.filterNot { x -> x == name }) }
    }

    fun toggleFavoriteBackupName(name: String) {
        updatePresets { p ->
            val next = if (name in p.favoriteBackupNames) p.favoriteBackupNames - name else p.favoriteBackupNames + name
            p.copy(favoriteBackupNames = next)
        }
    }

    fun saveCustomVersion(ver: String) {
        val trimmed = ver.trim()
        if (trimmed.isEmpty()) return
        val existing = (BackupChangelogDefaults.PREDEFINED_VERSIONS + _state.value.presets.customVersions)
        if (existing.any { it.equals(trimmed, ignoreCase = true) }) {
            postStatus("Version '$trimmed' already exists.")
            return
        }
        updatePresets { it.copy(customVersions = it.customVersions + trimmed) }
        postStatus("Saved custom version '$trimmed'.")
    }

    fun toggleAuthor(handle: String) {
        val clean = handle.trim()
        if (clean.isEmpty()) return
        mutateProject("Author selection") { p ->
            val current = p.authors.ifEmpty {
                p.author.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            }
            val next = if (current.any { it.equals(clean, ignoreCase = true) }) {
                current.filterNot { it.equals(clean, ignoreCase = true) }
            } else {
                current + clean
            }
            p.copy(authors = next, author = next.joinToString(", "))
        }
        updatePresets { p ->
            val rec = (listOf(clean) + p.recentAuthors.filterNot { it.equals(clean, true) }).take(10)
            p.copy(recentAuthors = rec)
        }
    }

    fun setAuthorsManual(raw: String) {
        val list = raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        mutateProject("Author edit") { it.copy(author = raw, authors = list) }
    }

    fun saveCustomAuthor(handle: String) {
        val trimmed = handle.trim()
        if (trimmed.isEmpty()) return
        val existing = BackupChangelogDefaults.PREDEFINED_AUTHORS + _state.value.presets.customAuthors
        if (existing.any { it.equals(trimmed, ignoreCase = true) }) {
            postStatus("Author '$trimmed' is already saved.")
            return
        }
        updatePresets { it.copy(customAuthors = it.customAuthors + trimmed) }
        postStatus("Saved author preset '$trimmed'.")
    }

    fun deleteCustomAuthor(handle: String) {
        updatePresets { it.copy(customAuthors = it.customAuthors.filterNot { x -> x == handle }) }
    }

    fun setCompatibility(compat: String) {
        mutateProject("Compatibility") { it.copy(compatibility = compat) }
        val trimmed = compat.trim()
        if (trimmed.isNotEmpty()) {
            updatePresets { p ->
                val rec = (listOf(trimmed) + p.recentCompatibilities.filterNot { it.equals(trimmed, true) }).take(10)
                p.copy(recentCompatibilities = rec)
            }
        }
    }

    fun saveCustomCompatibility(compat: String) {
        val trimmed = compat.trim()
        if (trimmed.isEmpty()) return
        val existing = BackupChangelogDefaults.PREDEFINED_COMPATIBILITIES + _state.value.presets.customCompatibilities
        if (existing.any { it.equals(trimmed, ignoreCase = true) }) {
            postStatus("Compatibility '$trimmed' already exists.")
            return
        }
        updatePresets { it.copy(customCompatibilities = it.customCompatibilities + trimmed) }
        postStatus("Saved compatibility preset.")
    }

    fun setReleaseDate(dateStr: String, markCustom: Boolean = true) {
        mutateProject("Release Date") { it.copy(releaseDate = dateStr, hasCustomDate = markCustom) }
    }

    fun setDateFormat(format: String) {
        mutateProject("Date format") { p ->
            val nextDate = if (p.hasCustomDate) p.releaseDate else BackupChangelogDefaults.currentDateFormatted(format)
            p.copy(dateFormat = format, releaseDate = nextDate)
        }
        updatePresets { it.copy(defaultDateFormat = format) }
    }

    fun resetDateToToday() {
        val fmt = _state.value.project.dateFormat
        mutateProject("Reset date to today") {
            it.copy(releaseDate = BackupChangelogDefaults.currentDateFormatted(fmt), hasCustomDate = false)
        }
        postStatus("Date reset to today.")
    }

    fun setIncludeHeader(include: Boolean) = mutateProject("Toggle header", recordUndo = false) { it.copy(includeHeader = include) }
    fun setIncludeNote(include: Boolean) = mutateProject("Toggle note", recordUndo = false) { it.copy(includeNote = include) }

    // --- Categories & Suggestions ---

    fun selectCategory(name: String?) {
        _state.update { it.copy(selectedCategoryName = name) }
        if (name != null) {
            updatePresets { p ->
                val rec = (listOf(name) + p.recentCategories.filterNot { it.equals(name, true) }).take(8)
                p.copy(recentCategories = rec)
            }
        }
    }

    fun updateSearchFilter(transform: (ChangelogSearchFilter) -> ChangelogSearchFilter) {
        _state.update { it.copy(searchFilter = transform(it.searchFilter)) }
    }

    fun commitSearchToHistory(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        val next = (listOf(trimmed) + _state.value.searchHistory.filterNot { it.equals(trimmed, true) }).take(25)
        _state.update { it.copy(searchHistory = next) }
        viewModelScope.launch(Dispatchers.IO) { store.saveSearchHistory(next) }
    }

    fun clearSearchHistory() {
        _state.update { it.copy(searchHistory = emptyList()) }
        viewModelScope.launch(Dispatchers.IO) { store.saveSearchHistory(emptyList()) }
    }

    fun addSuggestionToChangelog(suggestion: ChangelogSuggestion, targetCategory: String = suggestion.category): Boolean {
        val normTitle = suggestion.title.trim().lowercase(Locale.ROOT)
        val alreadyExists = _state.value.project.entries.any {
            it.category.equals(targetCategory, ignoreCase = true) && it.title.trim().lowercase(Locale.ROOT) == normTitle
        }
        if (alreadyExists) {
            postStatus("Already added to $targetCategory (duplicate prevented).")
            return false
        }
        mutateProject("Add '${suggestion.title}'") { p ->
            val maxOrder = (p.entries.maxOfOrNull { it.order } ?: -1) + 1
            val nextCatOrder = if (targetCategory in p.categoryOrder) p.categoryOrder else p.categoryOrder + targetCategory
            val newEntry = SelectedChangelogEntry(
                sourceSuggestionId = suggestion.id,
                category = targetCategory,
                title = suggestion.title.trim(),
                description = suggestion.description.trim(),
                bracketNumber = 1,
                order = maxOrder,
                isCustom = suggestion.isCustom
            )
            p.copy(
                entries = p.entries + newEntry,
                categoryOrder = nextCatOrder,
                hiddenCategories = p.hiddenCategories - targetCategory
            )
        }
        // Increment local usage popularity count
        val currentCount = _state.value.usageStats.suggestionUseCounts[suggestion.id] ?: 0
        val nextStats = _state.value.usageStats.copy(
            suggestionUseCounts = _state.value.usageStats.suggestionUseCounts + (suggestion.id to (currentCount + 1))
        )
        _state.update { it.copy(usageStats = nextStats, statusMessage = "Added to $targetCategory") }
        viewModelScope.launch(Dispatchers.IO) { store.saveUsageStats(nextStats) }
        return true
    }

    fun addBulkSuggestions(suggestions: List<ChangelogSuggestion>): Int {
        var added = 0
        mutateProject("Bulk add suggestions") { p ->
            val existingKeys = p.entries.map { "${it.category.lowercase(Locale.ROOT)}|${it.title.trim().lowercase(Locale.ROOT)}" }.toMutableSet()
            var nextOrder = (p.entries.maxOfOrNull { it.order } ?: -1) + 1
            val newEntries = mutableListOf<SelectedChangelogEntry>()
            val newCatOrder = p.categoryOrder.toMutableList()
            for (s in suggestions) {
                val key = "${s.category.lowercase(Locale.ROOT)}|${s.title.trim().lowercase(Locale.ROOT)}"
                if (existingKeys.add(key)) {
                    newEntries.add(
                        SelectedChangelogEntry(
                            sourceSuggestionId = s.id,
                            category = s.category,
                            title = s.title.trim(),
                            description = s.description.trim(),
                            bracketNumber = 1,
                            order = nextOrder++,
                            isCustom = s.isCustom
                        )
                    )
                    if (s.category !in newCatOrder) newCatOrder.add(s.category)
                    added++
                }
            }
            p.copy(entries = p.entries + newEntries, categoryOrder = newCatOrder)
        }
        postStatus(if (added > 0) "Added $added new suggestions." else "All visible suggestions were already added.")
        return added
    }

    fun addCustomEntryDirectly(category: String, title: String, description: String, bracketNumber: Int = 1) {
        val cleanTitle = title.trim()
        val cleanCat = category.trim().ifEmpty { "OTHER" }
        if (cleanTitle.isEmpty()) return
        mutateProject("Add custom entry") { p ->
            val maxOrder = (p.entries.maxOfOrNull { it.order } ?: -1) + 1
            val catOrder = if (cleanCat in p.categoryOrder) p.categoryOrder else p.categoryOrder + cleanCat
            p.copy(
                entries = p.entries + SelectedChangelogEntry(
                    category = cleanCat,
                    title = cleanTitle,
                    description = description.trim(),
                    bracketNumber = bracketNumber.coerceAtLeast(1),
                    order = maxOrder,
                    isCustom = true
                ),
                categoryOrder = catOrder
            )
        }
        postStatus("Added custom entry to $cleanCat.")
    }

    fun toggleFavoriteSuggestion(suggestionId: String) {
        val next = if (suggestionId in _state.value.favoriteIds) {
            _state.value.favoriteIds - suggestionId
        } else {
            _state.value.favoriteIds + suggestionId
        }
        _state.update { it.copy(favoriteIds = next) }
        viewModelScope.launch(Dispatchers.IO) { store.saveFavoriteIds(next) }
    }

    fun addCustomSuggestion(category: String, title: String, description: String) {
        val cleanCat = category.trim().ifEmpty { "OTHER" }
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        val newSug = ChangelogSuggestion(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            category = cleanCat,
            title = cleanTitle,
            description = description.trim(),
            isCustom = true,
            createdAtMs = System.currentTimeMillis()
        )
        val next = _state.value.customSuggestions + newSug
        val bundled = _state.value.bundledDb
        val unified = if (bundled != null) {
            BackupChangelogParser.buildUnifiedCategories(bundled, next, _state.value.customCategories)
        } else _state.value.unifiedCategories
        _state.update {
            it.copy(customSuggestions = next, unifiedCategories = unified, statusMessage = "Saved custom suggestion.")
        }
        viewModelScope.launch(Dispatchers.IO) { store.saveCustomSuggestions(next) }
    }

    fun updateCustomSuggestion(id: String, title: String, description: String, category: String) {
        val next = _state.value.customSuggestions.map {
            if (it.id == id) it.copy(title = title.trim(), description = description.trim(), category = category.trim()) else it
        }
        refreshUnifiedCategories(next, _state.value.customCategories)
        viewModelScope.launch(Dispatchers.IO) { store.saveCustomSuggestions(next) }
        postStatus("Updated custom suggestion.")
    }

    fun deleteCustomSuggestion(id: String) {
        val next = _state.value.customSuggestions.filterNot { it.id == id }
        refreshUnifiedCategories(next, _state.value.customCategories)
        viewModelScope.launch(Dispatchers.IO) { store.saveCustomSuggestions(next) }
        postStatus("Deleted custom suggestion.")
    }

    fun addCustomCategory(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val exists = _state.value.unifiedCategories.any { it.name.equals(clean, ignoreCase = true) }
        if (exists) {
            postStatus("Category '$clean' already exists.")
            return
        }
        val nextCats = _state.value.customCategories + clean
        refreshUnifiedCategories(_state.value.customSuggestions, nextCats)
        viewModelScope.launch(Dispatchers.IO) { store.saveCustomCategories(nextCats) }
        postStatus("Created category '$clean'.")
    }

    fun renameCustomCategory(oldName: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty() || clean.equals(oldName, ignoreCase = false)) return
        val nextCats = _state.value.customCategories.map { if (it == oldName) clean else it }
        val nextSugs = _state.value.customSuggestions.map { if (it.category == oldName) it.copy(category = clean) else it }
        refreshUnifiedCategories(nextSugs, nextCats)
        mutateProject("Rename category") { p ->
            p.copy(
                entries = p.entries.map { if (it.category == oldName) it.copy(category = clean) else it },
                categoryOrder = p.categoryOrder.map { if (it == oldName) clean else it }
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            store.saveCustomCategories(nextCats)
            store.saveCustomSuggestions(nextSugs)
        }
        postStatus("Renamed '$oldName' to '$clean'.")
    }

    fun deleteCustomCategory(name: String) {
        val nextCats = _state.value.customCategories.filterNot { it == name }
        val nextSugs = _state.value.customSuggestions.filterNot { it.category == name }
        refreshUnifiedCategories(nextSugs, nextCats)
        viewModelScope.launch(Dispatchers.IO) {
            store.saveCustomCategories(nextCats)
            store.saveCustomSuggestions(nextSugs)
        }
        postStatus("Removed custom category '$name'.")
    }

    private fun refreshUnifiedCategories(customSugs: List<ChangelogSuggestion>, customCats: List<String>) {
        val bundled = _state.value.bundledDb
        val unified = if (bundled != null) {
            BackupChangelogParser.buildUnifiedCategories(bundled, customSugs, customCats)
        } else _state.value.unifiedCategories
        _state.update {
            it.copy(customSuggestions = customSugs, customCategories = customCats, unifiedCategories = unified)
        }
    }

    // --- Selected Changelog Builder Actions ---

    fun updateEntry(entryId: String, title: String, description: String, bracketNumber: Int, category: String) {
        mutateProject("Edit entry") { p ->
            val cleanCat = category.trim().ifEmpty { "OTHER" }
            val nextCatOrder = if (cleanCat in p.categoryOrder) p.categoryOrder else p.categoryOrder + cleanCat
            p.copy(
                entries = p.entries.map {
                    if (it.id == entryId) {
                        it.copy(
                            title = title,
                            description = description,
                            bracketNumber = bracketNumber.coerceAtLeast(1),
                            category = cleanCat
                        )
                    } else it
                },
                categoryOrder = nextCatOrder
            )
        }
    }

    fun duplicateEntry(entryId: String) {
        mutateProject("Duplicate entry") { p ->
            val target = p.entries.find { it.id == entryId } ?: return@mutateProject p
            val maxOrder = (p.entries.maxOfOrNull { it.order } ?: -1) + 1
            val clone = target.copy(
                id = UUID.randomUUID().toString(),
                order = maxOrder,
                createdAtMs = System.currentTimeMillis()
            )
            p.copy(entries = p.entries + clone)
        }
        postStatus("Entry duplicated.")
    }

    fun deleteEntry(entryId: String) {
        mutateProject("Remove entry") { p ->
            p.copy(entries = p.entries.filterNot { it.id == entryId })
        }
    }

    fun moveEntryOrder(entryId: String, moveUp: Boolean) {
        mutateProject("Reorder entry") { p ->
            val target = p.entries.find { it.id == entryId } ?: return@mutateProject p
            val siblings = p.entries.filter { it.category == target.category }.sortedBy { it.order }.toMutableList()
            val idx = siblings.indexOfFirst { it.id == entryId }
            val swapIdx = if (moveUp) idx - 1 else idx + 1
            if (idx < 0 || swapIdx !in siblings.indices) return@mutateProject p
            val tmpOrder = siblings[idx].order
            val updatedA = siblings[idx].copy(order = siblings[swapIdx].order)
            val updatedB = siblings[swapIdx].copy(order = tmpOrder)
            val replacements = mapOf(updatedA.id to updatedA, updatedB.id to updatedB)
            p.copy(entries = p.entries.map { replacements[it.id] ?: it })
        }
    }

    fun moveCategoryOrder(category: String, moveUp: Boolean) {
        mutateProject("Reorder category") { p ->
            val present = BackupChangelogEngine.groupedVisibleEntries(p).map { it.first }.toMutableList()
            val idx = present.indexOf(category)
            val swapIdx = if (moveUp) idx - 1 else idx + 1
            if (idx < 0 || swapIdx !in present.indices) return@mutateProject p
            val tmp = present[idx]
            present[idx] = present[swapIdx]
            present[swapIdx] = tmp
            p.copy(categoryOrder = present)
        }
    }

    fun toggleCategoryVisibility(category: String) {
        mutateProject("Toggle category visibility", recordUndo = false) { p ->
            val next = if (category in p.hiddenCategories) p.hiddenCategories - category else p.hiddenCategories + category
            p.copy(hiddenCategories = next)
        }
    }

    fun clearCategory(category: String) {
        mutateProject("Clear $category") { p ->
            p.copy(entries = p.entries.filterNot { it.category == category })
        }
        postStatus("Cleared entries in $category.")
    }

    fun clearAllEntries() {
        mutateProject("Clear all entries") { p ->
            p.copy(entries = emptyList(), categoryOrder = emptyList(), hiddenCategories = emptySet())
        }
        postStatus("Cleared selected changelog entries.")
    }

    fun runFindAndReplace(find: String, replace: String, ignoreCase: Boolean = true) {
        val (updated, count) = BackupChangelogEngine.applyFindAndReplace(_state.value.project.entries, find, replace, ignoreCase)
        if (count == 0) {
            postStatus("No matches found for '$find'.")
            return
        }
        mutateProject("Find & replace") { it.copy(entries = updated) }
        postStatus("Updated $count field(s).")
    }

    fun cleanupAllWhitespace() {
        mutateProject("Cleanup whitespace") { p ->
            p.copy(
                entries = p.entries.map {
                    it.copy(
                        title = BackupChangelogEngine.cleanWhitespace(it.title),
                        description = BackupChangelogEngine.cleanWhitespace(it.description)
                    )
                },
                note = BackupChangelogEngine.cleanWhitespace(p.note)
            )
        }
        postStatus("Cleaned up whitespace.")
    }

    fun capitalizeAllTitles() {
        mutateProject("Capitalize titles") { p ->
            p.copy(
                entries = p.entries.map { it.copy(title = BackupChangelogEngine.capitalizeSentence(it.title)) }
            )
        }
        postStatus("Capitalized entry titles.")
    }

    // --- Note Section ---

    fun setNote(note: String) = mutateProject("Update note", recordUndo = false) { it.copy(note = note) }

    fun saveNoteToLibrary(title: String, body: String, asTemplate: Boolean = false) {
        val cleanBody = body.trim()
        if (cleanBody.isEmpty()) return
        val entry = SavedNoteEntry(
            title = title.trim().ifEmpty { "Saved Note" },
            body = cleanBody,
            isTemplate = asTemplate
        )
        val next = listOf(entry) + _state.value.savedNotes
        _state.update { it.copy(savedNotes = next, statusMessage = "Note saved to library.") }
        viewModelScope.launch(Dispatchers.IO) { store.saveNotes(next) }
    }

    fun deleteSavedNote(id: String) {
        val next = _state.value.savedNotes.filterNot { it.id == id }
        _state.update { it.copy(savedNotes = next) }
        viewModelScope.launch(Dispatchers.IO) { store.saveNotes(next) }
    }

    // --- Projects CRUD ---

    fun saveCurrentProjectExplicitly(customName: String? = null) {
        val updated = _state.value.project.copy(
            projectName = customName?.trim()?.takeIf { it.isNotEmpty() } ?: _state.value.project.projectName,
            updatedAtMs = System.currentTimeMillis()
        )
        val list = _state.value.projects.toMutableList()
        val idx = list.indexOfFirst { it.id == updated.id }
        if (idx >= 0) list[idx] = updated else list.add(0, updated)
        _state.update {
            it.copy(
                project = updated,
                projects = list,
                isDirty = false,
                statusMessage = "Project '${updated.projectName}' saved."
            )
        }
        viewModelScope.launch(Dispatchers.IO) { store.saveProjects(list) }
    }

    fun saveProjectAsNewCopy(newName: String) {
        val clean = newName.trim().ifEmpty { "${_state.value.project.projectName} (Copy)" }
        val copy = _state.value.project.copy(
            id = UUID.randomUUID().toString(),
            projectName = clean,
            createdAtMs = System.currentTimeMillis(),
            updatedAtMs = System.currentTimeMillis()
        )
        val list = listOf(copy) + _state.value.projects
        _state.update {
            it.copy(project = copy, projects = list, isDirty = false, statusMessage = "Saved copy '$clean'.")
        }
        viewModelScope.launch(Dispatchers.IO) { store.saveProjects(list) }
    }

    fun createNewProject(name: String = "New Changelog") {
        val fmt = _state.value.presets.defaultDateFormat
        val fresh = BackupChangelogProject(
            projectName = name.trim().ifEmpty { "New Changelog" },
            author = _state.value.presets.defaultAuthor,
            authors = _state.value.presets.defaultAuthor.split(",").map { it.trim() }.filter { it.isNotEmpty() },
            compatibility = _state.value.presets.defaultCompatibility,
            dateFormat = fmt,
            releaseDate = BackupChangelogDefaults.currentDateFormatted(fmt)
        )
        undoStack.clear()
        redoStack.clear()
        _state.update {
            it.copy(project = fresh, isDirty = false, canUndo = false, canRedo = false, statusMessage = "Created new project.")
        }
    }

    fun openProject(projectId: String) {
        val target = _state.value.projects.find { it.id == projectId } ?: return
        undoStack.clear()
        redoStack.clear()
        val nextStats = _state.value.usageStats.copy(lastOpenedProjectId = target.id)
        _state.update {
            it.copy(
                project = target,
                isDirty = false,
                canUndo = false,
                canRedo = false,
                usageStats = nextStats,
                statusMessage = "Opened '${target.projectName}'."
            )
        }
        viewModelScope.launch(Dispatchers.IO) { store.saveUsageStats(nextStats) }
    }

    fun duplicateProject(projectId: String) {
        val target = _state.value.projects.find { it.id == projectId } ?: return
        val copy = target.copy(
            id = UUID.randomUUID().toString(),
            projectName = "${target.projectName} (Copy)",
            createdAtMs = System.currentTimeMillis(),
            updatedAtMs = System.currentTimeMillis()
        )
        val next = listOf(copy) + _state.value.projects
        _state.update { it.copy(projects = next, statusMessage = "Duplicated '${target.projectName}'.") }
        viewModelScope.launch(Dispatchers.IO) { store.saveProjects(next) }
    }

    fun toggleFavoriteProject(projectId: String) {
        val next = _state.value.projects.map { if (it.id == projectId) it.copy(isFavorite = !it.isFavorite) else it }
        _state.update { it.copy(projects = next) }
        viewModelScope.launch(Dispatchers.IO) { store.saveProjects(next) }
    }

    fun toggleArchiveProject(projectId: String) {
        val next = _state.value.projects.map { if (it.id == projectId) it.copy(isArchived = !it.isArchived) else it }
        _state.update { it.copy(projects = next, statusMessage = "Updated archive status.") }
        viewModelScope.launch(Dispatchers.IO) { store.saveProjects(next) }
    }

    fun deleteProject(projectId: String) {
        val next = _state.value.projects.filterNot { it.id == projectId }
        _state.update { it.copy(projects = next, statusMessage = "Project deleted.") }
        viewModelScope.launch(Dispatchers.IO) { store.saveProjects(next) }
    }

    // --- Templates ---

    fun applyTemplate(template: BackupChangelogTemplate) {
        val fmt = _state.value.presets.defaultDateFormat
        val fresh = BackupChangelogProject(
            projectName = template.name,
            backupFile = template.backupFileHint,
            compatibility = template.compatibilityHint,
            author = _state.value.presets.defaultAuthor,
            authors = _state.value.presets.defaultAuthor.split(",").map { it.trim() }.filter { it.isNotEmpty() },
            dateFormat = fmt,
            releaseDate = BackupChangelogDefaults.currentDateFormatted(fmt),
            categoryOrder = template.defaultCategories,
            note = template.defaultNote,
            entries = template.sampleEntries.mapIndexed { idx, e ->
                e.copy(id = UUID.randomUUID().toString(), order = idx)
            }
        )
        undoStack.clear()
        redoStack.clear()
        _state.update {
            it.copy(
                project = fresh,
                isDirty = true,
                canUndo = false,
                canRedo = false,
                statusMessage = "Applied template '${template.name}'."
            )
        }
    }

    fun saveCurrentAsTemplate(name: String, description: String) {
        val p = _state.value.project
        val tpl = BackupChangelogTemplate(
            name = name.trim().ifEmpty { "My Template" },
            description = description.trim(),
            isBuiltIn = false,
            backupFileHint = p.backupFile,
            compatibilityHint = p.compatibility,
            defaultCategories = BackupChangelogEngine.groupedVisibleEntries(p).map { it.first },
            defaultNote = p.note,
            sampleEntries = p.entries
        )
        val next = _state.value.customTemplates + tpl
        _state.update { it.copy(customTemplates = next, statusMessage = "Saved template '${tpl.name}'.") }
        viewModelScope.launch(Dispatchers.IO) { store.saveCustomTemplates(next) }
    }

    fun deleteCustomTemplate(id: String) {
        val next = _state.value.customTemplates.filterNot { it.id == id }
        _state.update { it.copy(customTemplates = next, statusMessage = "Template deleted.") }
        viewModelScope.launch(Dispatchers.IO) { store.saveCustomTemplates(next) }
    }

    // --- Export / Import ---

    fun recordExport(format: String, fileName: String) {
        val p = _state.value.project
        val groups = BackupChangelogEngine.groupedVisibleEntries(p)
        val rec = ChangelogExportRecord(
            projectId = p.id,
            projectName = p.projectName,
            fileName = fileName,
            format = format,
            entryCount = groups.sumOf { it.second.size },
            categoryCount = groups.size
        )
        val nextHistory = (listOf(rec) + _state.value.exportHistory).take(100)
        val nextStats = if (format == "COPY") {
            _state.value.usageStats.copy(totalCopies = _state.value.usageStats.totalCopies + 1)
        } else {
            _state.value.usageStats.copy(totalExports = _state.value.usageStats.totalExports + 1)
        }
        _state.update { it.copy(exportHistory = nextHistory, usageStats = nextStats) }
        viewModelScope.launch(Dispatchers.IO) {
            store.saveExportHistory(nextHistory)
            store.saveUsageStats(nextStats)
        }
    }

    fun exportProjectJson(): String = store.projectToJson(_state.value.project).toString(2)

    fun importProjectJson(rawJson: String): Boolean {
        return runCatching {
            val imported = store.projectFromJson(JSONObject(rawJson))
                .copy(id = UUID.randomUUID().toString(), updatedAtMs = System.currentTimeMillis())
            val next = listOf(imported) + _state.value.projects
            _state.update {
                it.copy(project = imported, projects = next, statusMessage = "Imported project '${imported.projectName}'.")
            }
            viewModelScope.launch(Dispatchers.IO) { store.saveProjects(next) }
            true
        }.getOrElse {
            postError("Could not import project JSON: ${it.message}")
            false
        }
    }

    fun exportPdfToUri(uri: Uri, options: ChangelogExportOptions) {
        val projectSnapshot = _state.value.project
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val out = getApplication<Application>().contentResolver.openOutputStream(uri, "wt")
                        ?: error("Unable to open PDF output stream.")
                    out.use { BackupChangelogEngine.exportPdf(projectSnapshot, it, options) }
                }
            }
            result.onSuccess { pages ->
                recordExport("PDF", "${options.fileName}.pdf")
                postStatus("Exported PDF ($pages page${if (pages == 1) "" else "s"}).")
            }.onFailure {
                postError("PDF export failed: ${it.message}")
            }
        }
    }

    fun exportCustomSuggestionsJson(): String {
        val arr = JSONArray()
        _state.value.customSuggestions.forEach { s ->
            arr.put(JSONObject().apply {
                put("category", s.category)
                put("title", s.title)
                put("description", s.description)
            })
        }
        return JSONObject().apply {
            put("schemaVersion", 1)
            put("type", "custom_suggestions")
            put("items", arr)
        }.toString(2)
    }

    fun importCustomSuggestions(rawContent: String) {
        val parsed = runCatching {
            val trimmed = rawContent.trim()
            if (trimmed.startsWith("{") && JSONObject(trimmed).optString("type") == "custom_suggestions") {
                val items = JSONObject(trimmed).optJSONArray("items") ?: JSONArray()
                (0 until items.length()).mapNotNull { i ->
                    val o = items.optJSONObject(i) ?: return@mapNotNull null
                    val t = o.optString("title").trim()
                    if (t.isEmpty()) null else ChangelogSuggestion(
                        id = "custom_${UUID.randomUUID().toString().take(8)}",
                        category = o.optString("category", "OTHER").trim().ifEmpty { "OTHER" },
                        title = t,
                        description = o.optString("description").trim(),
                        isCustom = true,
                        createdAtMs = System.currentTimeMillis()
                    )
                }
            } else {
                BackupChangelogParser.parse(rawContent, "imported").categories.flatMap { c ->
                    c.suggestions.map { s ->
                        s.copy(id = "custom_${UUID.randomUUID().toString().take(8)}", isCustom = true, createdAtMs = System.currentTimeMillis())
                    }
                }
            }
        }.getOrElse { emptyList() }

        if (parsed.isEmpty()) {
            postError("No valid suggestions found in imported file.")
            return
        }
        val next = _state.value.customSuggestions + parsed
        refreshUnifiedCategories(next, _state.value.customCategories)
        viewModelScope.launch(Dispatchers.IO) { store.saveCustomSuggestions(next) }
        postStatus("Imported ${parsed.size} custom suggestions.")
    }

    fun restoreDefaultSuggestionsAndPreferences() {
        viewModelScope.launch(Dispatchers.IO) {
            store.resetCustomDatabaseAndPreferences()
            val bundled = BackupChangelogParser.loadBundledDatabase(getApplication(), forceReload = true)
            val unified = BackupChangelogParser.buildUnifiedCategories(bundled, emptyList(), emptyList())
            _state.update {
                it.copy(
                    bundledDb = bundled,
                    unifiedCategories = unified,
                    customSuggestions = emptyList(),
                    customCategories = emptyList(),
                    favoriteIds = emptySet(),
                    presets = BackupChangelogPresets(),
                    searchHistory = emptyList(),
                    statusMessage = "Restored default bundled database & preferences."
                )
            }
        }
    }

    fun updatePresets(transform: (BackupChangelogPresets) -> BackupChangelogPresets) {
        val next = transform(_state.value.presets)
        _state.update { it.copy(presets = next) }
        viewModelScope.launch(Dispatchers.IO) { store.savePresets(next) }
    }
}
