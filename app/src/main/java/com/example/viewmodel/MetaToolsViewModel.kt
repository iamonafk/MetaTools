package com.example.viewmodel

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ClipboardWriteResult
import com.example.data.CompareSearchIndex
import com.example.data.FlagAnalysisAdvancedEngine
import com.example.data.FlagAnalysisEngine
import com.example.data.FlagAnalysisSearchEngine
import com.example.data.MappingChangelogEngine
import com.example.data.MappingChangelogExportCenterEngine
import com.example.data.MappingChangelogStorage
import com.example.data.MappingCompareEngine
import com.example.data.MappingCompareHandoff
import com.example.data.MappingCompareHandoffPayload
import com.example.data.MappingDiagnosticsParser
import com.example.data.MappingGovernanceEngine
import com.example.data.MappingIndex
import com.example.data.MappingIndexService
import com.example.data.MappingIntelligenceAnalyzer
import com.example.data.MappingMergeEngine
import com.example.data.MappingMergeStorage
import com.example.data.MappingResult
import com.example.data.MappingVersionHistoryEngine
import com.example.data.MetaConfigRepository
import com.example.data.MetaToolsSharedUtils
import com.example.data.SafeClipboardHelper
import com.example.data.StreamingJsonIo
import com.example.data.perf.OperationProgressState
import com.example.data.perf.PerformanceDiagnosticsManager
import com.example.data.perf.ProcessingStage
import com.example.model.AmbiguousResolutionAction
import com.example.model.AnalysisDashboardStats
import com.example.model.AnalysisExportOptions
import com.example.model.AnalyzedUniversalFlag
import com.example.model.BackupComparisonReport
import com.example.model.BackupIntegrityReport
import com.example.model.CatalogDisplayMode
import com.example.model.CatalogFlagItem
import com.example.model.CatalogScopeFilter
import com.example.model.CatalogSortOption
import com.example.model.CategoryDistributionStat
import com.example.model.CategoryValidationResult
import com.example.model.ChangelogCompareResult
import com.example.model.ChangelogDocument
import com.example.model.ChangelogEditorSnapshot
import com.example.model.ChangelogExportFormat
import com.example.model.ChangelogExportType
import com.example.model.ChangelogSectionType
import com.example.model.ChangelogTemplateConfig
import com.example.model.CollectionComparisonResult
import com.example.model.CompareFilterPreferences
import com.example.model.CompareFilterTab
import com.example.model.CompareHistoryRecord
import com.example.model.CompareMode
import com.example.model.CompareQuickFilter
import com.example.model.CompareResultSection
import com.example.model.CompareSectionTab
import com.example.model.CompareSource
import com.example.model.CompareSourceSlot
import com.example.model.ComparisonFilterConfig
import com.example.model.ComparisonReport
import com.example.model.CustomRuleType
import com.example.model.CustomValidationRule
import com.example.model.ExportCenterCardData
import com.example.model.ExportCenterCardOptions
import com.example.model.ExportCenterHistoryRecord
import com.example.model.ExportCenterSortMode
import com.example.model.ExportFileFormat
import com.example.model.ExportReportType
import com.example.model.FlagActivityHistoryItem
import com.example.model.FlagAnalysisDisplayItem
import com.example.model.FlagAnalysisFilter
import com.example.model.FlagAnalysisSearchMode
import com.example.model.FlagCategory
import com.example.model.FlagChangeHistoryEntry
import com.example.model.FlagSearchResult
import com.example.model.FlagVersionLifecycle
import com.example.model.FrequentlyModifiedFlagItem
import com.example.model.GrowthForecastReport
import com.example.model.LoadedBackupSlot
import com.example.model.MappingAnalyticsSummaryMetrics
import com.example.model.MappingGovernanceAuditReport
import com.example.model.MappingMergeHistoryRecord
import com.example.model.MappingMergeResult
import com.example.model.MappingMergeSnapshotRecord
import com.example.model.MappingSnapshotRecord
import com.example.model.MappingSource
import com.example.model.MergeConflictResolution
import com.example.model.MergeDiffKind
import com.example.model.MergeExecutionMode
import com.example.model.MergePreviewReport
import com.example.model.ModifiedStateFilter
import com.example.model.MultiFileComparisonReport
import com.example.model.OriginalStateFilter
import com.example.model.ParsedBackupState
import com.example.model.SavedChangelogRecord
import com.example.model.SavedChangelogRevision
import com.example.model.SavedFlagCollection
import com.example.model.SavedMappingVersionEntry
import com.example.model.SessionDiffReport
import com.example.model.SourcePreviewInfo
import com.example.model.SubFlag
import com.example.model.ThreeWayComparisonReport
import com.example.model.UniversalFlag
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

enum class AppTab {
    HOME,
    FLAGS,
    TOOLS,
    PROFILE
}

enum class ActiveToolTab {
    MAPPING_COMPARE,
    CODE_TO_NAME_CONVERTER,
    FLAG_INFORMATION,
    FLAG_ANALYSIS,
    IBACKUP_CONVERTER,
    FLAG_TRANSFER_MANAGER,
    BACKUP_FILE_MAKER,
    MAPPING_COMPARATOR_BACKUP_UPDATER,
    BACKUP_MERGE_TOOL
}

data class CategoryCountsSummary(
    val totalSubFlags: Int,
    val enabledSubFlags: Int,
    val modifiedCount: Int
)

data class FlagAnalysisUiComputedState(
    val stats: AnalysisDashboardStats = AnalysisDashboardStats(0, 0, 0, 0, 0, 0, 0f),
    val filteredFlags: List<AnalyzedUniversalFlag> = emptyList(),
    val categoryGroups: Map<String, List<AnalyzedUniversalFlag>> = emptyMap(),
    val categoryCounts: Map<String, CategoryCountsSummary> = emptyMap(),
    val displayItems: List<FlagAnalysisDisplayItem> = emptyList(),
    val categoryDisplayGroups: Map<String, List<FlagAnalysisDisplayItem>> = emptyMap()
)

sealed class UiEvent {
    data class ShowToast(val message: String) : UiEvent()
    data class ShareText(val text: String, val title: String) : UiEvent()
    data class ShareFile(val uri: Uri, val mimeType: String, val title: String) : UiEvent()
}

@OptIn(FlowPreview::class)
class MetaToolsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = MetaConfigRepository(application)
    private val prefs = application.getSharedPreferences("metatools_prefs", Context.MODE_PRIVATE)

    private val _currentTab = MutableStateFlow(AppTab.FLAGS)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    private val _activeToolTab = MutableStateFlow(ActiveToolTab.MAPPING_COMPARE)
    val activeToolTab: StateFlow<ActiveToolTab> = _activeToolTab.asStateFlow()

    private val _showDiagnosticsScreen = MutableStateFlow(false)
    val showDiagnosticsScreen: StateFlow<Boolean> = _showDiagnosticsScreen.asStateFlow()

    private val _operationProgress = MutableStateFlow<OperationProgressState?>(null)
    val operationProgress: StateFlow<OperationProgressState?> = _operationProgress.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _mappingSource = MutableStateFlow<MappingSource?>(null)
    val mappingSource: StateFlow<MappingSource?> = _mappingSource.asStateFlow()

    private val _categories = MutableStateFlow<List<FlagCategory>>(emptyList())
    val categories: StateFlow<List<FlagCategory>> = _categories.asStateFlow()

    private val _hasCustomMapping = MutableStateFlow(false)
    val hasCustomMapping: StateFlow<Boolean> = _hasCustomMapping.asStateFlow()

    // Expanded category ID (null if none expanded, or set of expanded category IDs)
    private val _expandedCategories = MutableStateFlow<Set<String>>(emptySet())
    val expandedCategories: StateFlow<Set<String>> = _expandedCategories.asStateFlow()

    // Incremental pagination limit per category on Flags tab (preserved across tab switches)
    private val _categoryDisplayLimits = MutableStateFlow<Map<String, Int>>(emptyMap())
    val categoryDisplayLimits: StateFlow<Map<String, Int>> = _categoryDisplayLimits.asStateFlow()

    // Expanded universal flags IDs (for sub-flag disclosure)
    private val _expandedFlags = MutableStateFlow<Set<String>>(emptySet())
    val expandedFlags: StateFlow<Set<String>> = _expandedFlags.asStateFlow()

    // Cache of category flags loaded for expanded categories
    private val _categoryFlagsMap = MutableStateFlow<Map<String, List<UniversalFlag>>>(emptyMap())
    val categoryFlagsMap: StateFlow<Map<String, List<UniversalFlag>>> = _categoryFlagsMap.asStateFlow()

    // Search state
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<FlagSearchResult>>(emptyList())
    val searchResults: StateFlow<List<FlagSearchResult>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _recentSearches = MutableStateFlow<List<String>>(emptyList())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    private val _uiEvents = MutableSharedFlow<UiEvent>()
    val uiEvents: SharedFlow<UiEvent> = _uiEvents.asSharedFlow()

    val flagsStudio: FlagsStudioController = FlagsStudioController(
        application = application,
        scope = viewModelScope,
        emitUiEvent = { event -> _uiEvents.emit(event) }
    )

    // Settings sheet visibility & direct deep-link route target
    private val _showSettingsSheet = MutableStateFlow(false)
    val showSettingsSheet: StateFlow<Boolean> = _showSettingsSheet.asStateFlow()

    private val _settingsRouteTarget = MutableStateFlow(SettingsRouteTarget.ROOT)
    val settingsRouteTarget: StateFlow<SettingsRouteTarget> = _settingsRouteTarget.asStateFlow()

    private val _settingsDirectEntry = MutableStateFlow(false)
    val settingsDirectEntry: StateFlow<Boolean> = _settingsDirectEntry.asStateFlow()

    // Mapping source selector dialog
    private val _showSourceDialog = MutableStateFlow(false)
    val showSourceDialog: StateFlow<Boolean> = _showSourceDialog.asStateFlow()

    // Part A: Merge Mapping dialog & workflow state (Settings -> Mapping File Options -> Merge Mapping)
    private val _showMergeMappingDialog = MutableStateFlow(false)
    val showMergeMappingDialog: StateFlow<Boolean> = _showMergeMappingDialog.asStateFlow()

    private val _mergePreviewReport = MutableStateFlow<MergePreviewReport?>(null)
    val mergePreviewReport: StateFlow<MergePreviewReport?> = _mergePreviewReport.asStateFlow()

    private val _mergeMode = MutableStateFlow(MergeExecutionMode.FULL_ADDITIVE)
    val mergeMode: StateFlow<MergeExecutionMode> = _mergeMode.asStateFlow()

    private val _mergeConflictResolution = MutableStateFlow(MergeConflictResolution.KEEP_BASE)
    val mergeConflictResolution: StateFlow<MergeConflictResolution> = _mergeConflictResolution.asStateFlow()

    private val _mergeSearchQuery = MutableStateFlow("")
    val mergeSearchQuery: StateFlow<String> = _mergeSearchQuery.asStateFlow()

    private val _mergeDiffFilter = MutableStateFlow<MergeDiffKind?>(null)
    val mergeDiffFilter: StateFlow<MergeDiffKind?> = _mergeDiffFilter.asStateFlow()

    private val _mergeCategoryFilter = MutableStateFlow<String?>(null)
    val mergeCategoryFilter: StateFlow<String?> = _mergeCategoryFilter.asStateFlow()

    private val _isMergingMapping = MutableStateFlow(false)
    val isMergingMapping: StateFlow<Boolean> = _isMergingMapping.asStateFlow()

    private val _lastMergeResult = MutableStateFlow<MappingMergeResult?>(null)
    val lastMergeResult: StateFlow<MappingMergeResult?> = _lastMergeResult.asStateFlow()

    private val _mergeHistory = MutableStateFlow<List<MappingMergeHistoryRecord>>(emptyList())
    val mergeHistory: StateFlow<List<MappingMergeHistoryRecord>> = _mergeHistory.asStateFlow()

    private val _mergeSnapshots = MutableStateFlow<List<MappingMergeSnapshotRecord>>(emptyList())
    val mergeSnapshots: StateFlow<List<MappingMergeSnapshotRecord>> = _mergeSnapshots.asStateFlow()

    private val _isMergedMappingActive = MutableStateFlow(false)
    val isMergedMappingActive: StateFlow<Boolean> = _isMergedMappingActive.asStateFlow()

    // Mapping comparison state
    private val _availableCompareSources = MutableStateFlow<List<CompareSource>>(listOf(CompareSource.BuiltIn))
    val availableCompareSources: StateFlow<List<CompareSource>> = _availableCompareSources.asStateFlow()

    private val _oldCompareSource = MutableStateFlow<CompareSource>(CompareSource.BuiltIn)
    val oldCompareSource: StateFlow<CompareSource> = _oldCompareSource.asStateFlow()

    private val _newCompareSource = MutableStateFlow<CompareSource?>(null)
    val newCompareSource: StateFlow<CompareSource?> = _newCompareSource.asStateFlow()

    private val _oldSourcePreview = MutableStateFlow<SourcePreviewInfo?>(null)
    val oldSourcePreview: StateFlow<SourcePreviewInfo?> = _oldSourcePreview.asStateFlow()

    private val _newSourcePreview = MutableStateFlow<SourcePreviewInfo?>(null)
    val newSourcePreview: StateFlow<SourcePreviewInfo?> = _newSourcePreview.asStateFlow()

    private val _isComparing = MutableStateFlow(false)
    val isComparing: StateFlow<Boolean> = _isComparing.asStateFlow()

    private val _comparisonReport = MutableStateFlow<ComparisonReport?>(null)
    val comparisonReport: StateFlow<ComparisonReport?> = _comparisonReport.asStateFlow()

    private val _compareSectionTab = MutableStateFlow(CompareSectionTab.CHANGES)
    val compareSectionTab: StateFlow<CompareSectionTab> = _compareSectionTab.asStateFlow()

    private val _compareFilterTab = MutableStateFlow(CompareFilterTab.ALL)
    val compareFilterTab: StateFlow<CompareFilterTab> = _compareFilterTab.asStateFlow()

    private val _compareQuickFilter = MutableStateFlow(CompareQuickFilter.ALL)
    val compareQuickFilter: StateFlow<CompareQuickFilter> = _compareQuickFilter.asStateFlow()

    private val _compareSearchQuery = MutableStateFlow("")
    val compareSearchQuery: StateFlow<String> = _compareSearchQuery.asStateFlow()

    private val _catalogCategoryFilter = MutableStateFlow("See All Flags")
    val catalogCategoryFilter: StateFlow<String> = _catalogCategoryFilter.asStateFlow()

    private val _catalogSortOption = MutableStateFlow(CatalogSortOption.ALPHABETICAL)
    val catalogSortOption: StateFlow<CatalogSortOption> = _catalogSortOption.asStateFlow()

    private val _catalogScopeFilter = MutableStateFlow(CatalogScopeFilter.ALL)
    val catalogScopeFilter: StateFlow<CatalogScopeFilter> = _catalogScopeFilter.asStateFlow()

    private val _selectedCatalogFlagDetail = MutableStateFlow<CatalogFlagItem?>(null)
    val selectedCatalogFlagDetail: StateFlow<CatalogFlagItem?> = _selectedCatalogFlagDetail.asStateFlow()

    private val _compareHistory = MutableStateFlow<List<CompareHistoryRecord>>(emptyList())
    val compareHistory: StateFlow<List<CompareHistoryRecord>> = _compareHistory.asStateFlow()

    // Advanced Compare & Analyzer state (3+/Multi-file, Session Diff, 15 Sections, Filters, Productivity)
    private val _compareMode = MutableStateFlow(CompareMode.TWO_FILE)
    val compareMode: StateFlow<CompareMode> = _compareMode.asStateFlow()

    private val _multiCompareSlots = MutableStateFlow(
        listOf(
            CompareSourceSlot(id = "slot_1", label = "Mapping #1 (Baseline)", source = CompareSource.BuiltIn),
            CompareSourceSlot(id = "slot_2", label = "Mapping #2"),
            CompareSourceSlot(id = "slot_3", label = "Mapping #3")
        )
    )
    val multiCompareSlots: StateFlow<List<CompareSourceSlot>> = _multiCompareSlots.asStateFlow()

    private val _multiFileReport = MutableStateFlow<MultiFileComparisonReport?>(null)
    val multiFileReport: StateFlow<MultiFileComparisonReport?> = _multiFileReport.asStateFlow()

    private val _sessionDiffReport = MutableStateFlow<SessionDiffReport?>(null)
    val sessionDiffReport: StateFlow<SessionDiffReport?> = _sessionDiffReport.asStateFlow()

    private val _activeResultSection = MutableStateFlow(CompareResultSection.OVERVIEW)
    val activeResultSection: StateFlow<CompareResultSection> = _activeResultSection.asStateFlow()

    private val _selectedCatalogCategories = MutableStateFlow<Set<String>>(emptySet())
    val selectedCatalogCategories: StateFlow<Set<String>> = _selectedCatalogCategories.asStateFlow()

    private val _namespaceFilter = MutableStateFlow("All")
    val namespaceFilter: StateFlow<String> = _namespaceFilter.asStateFlow()

    private val _exactSubflagCountFilter = MutableStateFlow<Int?>(null)
    val exactSubflagCountFilter: StateFlow<Int?> = _exactSubflagCountFilter.asStateFlow()

    private val _onlyInOneMappingFilter = MutableStateFlow(false)
    val onlyInOneMappingFilter: StateFlow<Boolean> = _onlyInOneMappingFilter.asStateFlow()

    private val _favoritesOnlyFilter = MutableStateFlow(false)
    val favoritesOnlyFilter: StateFlow<Boolean> = _favoritesOnlyFilter.asStateFlow()

    private val _favoriteFlagNames = MutableStateFlow<Set<String>>(emptySet())
    val favoriteFlagNames: StateFlow<Set<String>> = _favoriteFlagNames.asStateFlow()

    private val _catalogDisplayMode = MutableStateFlow(CatalogDisplayMode.EXPANDED)
    val catalogDisplayMode: StateFlow<CatalogDisplayMode> = _catalogDisplayMode.asStateFlow()

    private val _expandAllCatalogCategories = MutableStateFlow(false)
    val expandAllCatalogCategories: StateFlow<Boolean> = _expandAllCatalogCategories.asStateFlow()

    private val _selectedResultKeys = MutableStateFlow<Set<String>>(emptySet())
    val selectedResultKeys: StateFlow<Set<String>> = _selectedResultKeys.asStateFlow()

    private val _compareSearchHistory = MutableStateFlow<List<String>>(emptyList())
    val compareSearchHistory: StateFlow<List<String>> = _compareSearchHistory.asStateFlow()

    private val _compareSearchIndex = MutableStateFlow<CompareSearchIndex?>(null)
    val compareSearchIndex: StateFlow<CompareSearchIndex?> = _compareSearchIndex.asStateFlow()

    // Tool 1 Advanced Governance, 3-Way, Snapshots, Rules & Trends state
    private val _threeWayBaseSource = MutableStateFlow<CompareSource>(CompareSource.BuiltIn)
    val threeWayBaseSource: StateFlow<CompareSource> = _threeWayBaseSource.asStateFlow()

    private val _threeWaySourceA = MutableStateFlow<CompareSource?>(null)
    val threeWaySourceA: StateFlow<CompareSource?> = _threeWaySourceA.asStateFlow()

    private val _threeWaySourceB = MutableStateFlow<CompareSource?>(null)
    val threeWaySourceB: StateFlow<CompareSource?> = _threeWaySourceB.asStateFlow()

    private val _threeWayReport = MutableStateFlow<ThreeWayComparisonReport?>(null)
    val threeWayReport: StateFlow<ThreeWayComparisonReport?> = _threeWayReport.asStateFlow()

    private val _governanceAudit = MutableStateFlow<MappingGovernanceAuditReport?>(null)
    val governanceAudit: StateFlow<MappingGovernanceAuditReport?> = _governanceAudit.asStateFlow()

    private val _growthForecast = MutableStateFlow<GrowthForecastReport?>(null)
    val growthForecast: StateFlow<GrowthForecastReport?> = _growthForecast.asStateFlow()

    private val _mappingSnapshots = MutableStateFlow<List<MappingSnapshotRecord>>(emptyList())
    val mappingSnapshots: StateFlow<List<MappingSnapshotRecord>> = _mappingSnapshots.asStateFlow()

    private val _customValidationRules = MutableStateFlow<List<CustomValidationRule>>(emptyList())
    val customValidationRules: StateFlow<List<CustomValidationRule>> = _customValidationRules.asStateFlow()

    private val _bulkCategoryValidation = MutableStateFlow<List<CategoryValidationResult>>(emptyList())
    val bulkCategoryValidation: StateFlow<List<CategoryValidationResult>> = _bulkCategoryValidation.asStateFlow()

    private val _selectedSubFlagKeys = MutableStateFlow<Set<String>>(emptySet())
    val selectedSubFlagKeys: StateFlow<Set<String>> = _selectedSubFlagKeys.asStateFlow()

    private val _frequentlyModifiedFlags = MutableStateFlow<List<FrequentlyModifiedFlagItem>>(emptyList())
    val frequentlyModifiedFlags: StateFlow<List<FrequentlyModifiedFlagItem>> = _frequentlyModifiedFlags.asStateFlow()

    private val _flagActivityTimeline = MutableStateFlow<List<FlagActivityHistoryItem>>(emptyList())
    val flagActivityTimeline: StateFlow<List<FlagActivityHistoryItem>> = _flagActivityTimeline.asStateFlow()

    private val _activitySearchQuery = MutableStateFlow("")
    val activitySearchQuery: StateFlow<String> = _activitySearchQuery.asStateFlow()

    // Flag Analysis State & Management + Tool 4 Advanced Features
    private val _flagAnalysisState = MutableStateFlow<ParsedBackupState?>(null)
    val flagAnalysisState: StateFlow<ParsedBackupState?> = _flagAnalysisState.asStateFlow()

    private val _isAnalyzingBackup = MutableStateFlow(false)
    val isAnalyzingBackup: StateFlow<Boolean> = _isAnalyzingBackup.asStateFlow()

    private val _flagAnalysisSearchQuery = MutableStateFlow("")
    val flagAnalysisSearchQuery: StateFlow<String> = _flagAnalysisSearchQuery.asStateFlow()

    private val _flagAnalysisFilter = MutableStateFlow(FlagAnalysisFilter.ALL)
    val flagAnalysisFilter: StateFlow<FlagAnalysisFilter> = _flagAnalysisFilter.asStateFlow()

    private val _originalStateFilter = MutableStateFlow(OriginalStateFilter.ANY)
    val originalStateFilter: StateFlow<OriginalStateFilter> = _originalStateFilter.asStateFlow()

    private val _modifiedStateFilter = MutableStateFlow(ModifiedStateFilter.ANY)
    val modifiedStateFilter: StateFlow<ModifiedStateFilter> = _modifiedStateFilter.asStateFlow()

    private val _selectedAnalysisSubFlags = MutableStateFlow<Set<String>>(emptySet())
    val selectedAnalysisSubFlags: StateFlow<Set<String>> = _selectedAnalysisSubFlags.asStateFlow()

    private val _analysisChangeHistory = MutableStateFlow<List<FlagChangeHistoryEntry>>(emptyList())
    val analysisChangeHistory: StateFlow<List<FlagChangeHistoryEntry>> = _analysisChangeHistory.asStateFlow()

    private val _loadedBackupSlots = MutableStateFlow<List<LoadedBackupSlot>>(emptyList())
    val loadedBackupSlots: StateFlow<List<LoadedBackupSlot>> = _loadedBackupSlots.asStateFlow()

    private val _activeBackupSlotId = MutableStateFlow<String?>(null)
    val activeBackupSlotId: StateFlow<String?> = _activeBackupSlotId.asStateFlow()

    private val _multiBackupCompareReport = MutableStateFlow<BackupComparisonReport?>(null)
    val multiBackupCompareReport: StateFlow<BackupComparisonReport?> = _multiBackupCompareReport.asStateFlow()

    private val _savedAnalysisCollections = MutableStateFlow<List<SavedFlagCollection>>(emptyList())
    val savedAnalysisCollections: StateFlow<List<SavedFlagCollection>> = _savedAnalysisCollections.asStateFlow()

    private val _collectionComparisonResult = MutableStateFlow<CollectionComparisonResult?>(null)
    val collectionComparisonResult: StateFlow<CollectionComparisonResult?> = _collectionComparisonResult.asStateFlow()

    private val _analysisIntegrityReport = MutableStateFlow<BackupIntegrityReport?>(null)
    val analysisIntegrityReport: StateFlow<BackupIntegrityReport?> = _analysisIntegrityReport.asStateFlow()

    private val _analysisCategoryStats = MutableStateFlow<List<CategoryDistributionStat>>(emptyList())
    val analysisCategoryStats: StateFlow<List<CategoryDistributionStat>> = _analysisCategoryStats.asStateFlow()

    private val _hasSavedAnalysisSession = MutableStateFlow(false)
    val hasSavedAnalysisSession: StateFlow<Boolean> = _hasSavedAnalysisSession.asStateFlow()

    private val _flagAnalysisComputed = MutableStateFlow(FlagAnalysisUiComputedState())
    val flagAnalysisComputed: StateFlow<FlagAnalysisUiComputedState> = _flagAnalysisComputed.asStateFlow()

    private val _expandedAnalysisCategories = MutableStateFlow<Set<String>>(emptySet())
    val expandedAnalysisCategories: StateFlow<Set<String>> = _expandedAnalysisCategories.asStateFlow()

    private val _analysisCategoryDisplayLimits = MutableStateFlow<Map<String, Int>>(emptyMap())
    val analysisCategoryDisplayLimits: StateFlow<Map<String, Int>> = _analysisCategoryDisplayLimits.asStateFlow()

    // Flag Analysis Advanced Search State
    private val _flagAnalysisSearchMode = MutableStateFlow(FlagAnalysisSearchMode.PARTIAL)
    val flagAnalysisSearchMode: StateFlow<FlagAnalysisSearchMode> = _flagAnalysisSearchMode.asStateFlow()

    private val _flagAnalysisSubFlagsOnly = MutableStateFlow(false)
    val flagAnalysisSubFlagsOnly: StateFlow<Boolean> = _flagAnalysisSubFlagsOnly.asStateFlow()

    private val _flagAnalysisMappedOnly = MutableStateFlow(false)
    val flagAnalysisMappedOnly: StateFlow<Boolean> = _flagAnalysisMappedOnly.asStateFlow()

    private val _flagAnalysisSelectedOnly = MutableStateFlow(false)
    val flagAnalysisSelectedOnly: StateFlow<Boolean> = _flagAnalysisSelectedOnly.asStateFlow()

    private val _flagAnalysisRecentSearches = MutableStateFlow<List<String>>(emptyList())
    val flagAnalysisRecentSearches: StateFlow<List<String>> = _flagAnalysisRecentSearches.asStateFlow()

    private val _flagAnalysisFavoriteSearches = MutableStateFlow<List<String>>(emptyList())
    val flagAnalysisFavoriteSearches: StateFlow<List<String>> = _flagAnalysisFavoriteSearches.asStateFlow()

    // Smart Changelog, Filter Presets, Analytics & Mapping Version History State
    private var unfilteredComparisonReport: ComparisonReport? = null
    private val changelogUndoStack = ArrayDeque<ChangelogEditorSnapshot>(30)
    private val changelogRedoStack = ArrayDeque<ChangelogEditorSnapshot>(30)

    private val _changelogApplication = MutableStateFlow("Instagram")
    val changelogApplication: StateFlow<String> = _changelogApplication.asStateFlow()

    private val _changelogVersion = MutableStateFlow("")
    val changelogVersion: StateFlow<String> = _changelogVersion.asStateFlow()

    private val _availableChangelogTemplates = MutableStateFlow(MappingChangelogEngine.builtInTemplates())
    val availableChangelogTemplates: StateFlow<List<ChangelogTemplateConfig>> = _availableChangelogTemplates.asStateFlow()

    private val _activeChangelogTemplate = MutableStateFlow(MappingChangelogEngine.builtInTemplates().first())
    val activeChangelogTemplate: StateFlow<ChangelogTemplateConfig> = _activeChangelogTemplate.asStateFlow()

    private val _currentChangelogDoc = MutableStateFlow<ChangelogDocument?>(null)
    val currentChangelogDoc: StateFlow<ChangelogDocument?> = _currentChangelogDoc.asStateFlow()

    private val _changelogRawText = MutableStateFlow("")
    val changelogRawText: StateFlow<String> = _changelogRawText.asStateFlow()

    private val _canUndoChangelog = MutableStateFlow(false)
    val canUndoChangelog: StateFlow<Boolean> = _canUndoChangelog.asStateFlow()

    private val _canRedoChangelog = MutableStateFlow(false)
    val canRedoChangelog: StateFlow<Boolean> = _canRedoChangelog.asStateFlow()

    private val _savedChangelogs = MutableStateFlow<List<SavedChangelogRecord>>(emptyList())
    val savedChangelogs: StateFlow<List<SavedChangelogRecord>> = _savedChangelogs.asStateFlow()

    private val _changelogCompareResult = MutableStateFlow<ChangelogCompareResult?>(null)
    val changelogCompareResult: StateFlow<ChangelogCompareResult?> = _changelogCompareResult.asStateFlow()

    private val _comparisonFilterConfig = MutableStateFlow(ComparisonFilterConfig())
    val comparisonFilterConfig: StateFlow<ComparisonFilterConfig> = _comparisonFilterConfig.asStateFlow()

    private val _savedFilterPresets = MutableStateFlow<List<ComparisonFilterConfig>>(emptyList())
    val savedFilterPresets: StateFlow<List<ComparisonFilterConfig>> = _savedFilterPresets.asStateFlow()

    private val _analyticsMetrics = MutableStateFlow<MappingAnalyticsSummaryMetrics?>(null)
    val analyticsMetrics: StateFlow<MappingAnalyticsSummaryMetrics?> = _analyticsMetrics.asStateFlow()

    private val _mappingVersionHistory = MutableStateFlow<List<SavedMappingVersionEntry>>(emptyList())
    val mappingVersionHistory: StateFlow<List<SavedMappingVersionEntry>> = _mappingVersionHistory.asStateFlow()

    private val _flagTimelineQuery = MutableStateFlow("")
    val flagTimelineQuery: StateFlow<String> = _flagTimelineQuery.asStateFlow()

    private val _flagTimelineResult = MutableStateFlow<FlagVersionLifecycle?>(null)
    val flagTimelineResult: StateFlow<FlagVersionLifecycle?> = _flagTimelineResult.asStateFlow()

    // Changelog Export Center State (4 Independent Export Options + History + Ambiguous Review)
    private val _exportCenterOptions = MutableStateFlow(
        ChangelogExportType.entries.associateWith { ExportCenterCardOptions() }
    )
    val exportCenterOptions: StateFlow<Map<ChangelogExportType, ExportCenterCardOptions>> = _exportCenterOptions.asStateFlow()

    private val _exportCenterCards = MutableStateFlow<Map<ChangelogExportType, ExportCenterCardData>>(emptyMap())
    val exportCenterCards: StateFlow<Map<ChangelogExportType, ExportCenterCardData>> = _exportCenterCards.asStateFlow()

    private val _ambiguousResolutions = MutableStateFlow<Map<String, AmbiguousResolutionAction>>(emptyMap())
    val ambiguousResolutions: StateFlow<Map<String, AmbiguousResolutionAction>> = _ambiguousResolutions.asStateFlow()

    private val _overriddenSplitReliableKeys = MutableStateFlow<Set<String>>(emptySet())
    val overriddenSplitReliableKeys: StateFlow<Set<String>> = _overriddenSplitReliableKeys.asStateFlow()

    private val _recentChangelogVersions = MutableStateFlow<List<String>>(emptyList())
    val recentChangelogVersions: StateFlow<List<String>> = _recentChangelogVersions.asStateFlow()

    private val _exportCenterHistory = MutableStateFlow<List<ExportCenterHistoryRecord>>(emptyList())
    val exportCenterHistory: StateFlow<List<ExportCenterHistoryRecord>> = _exportCenterHistory.asStateFlow()

    private val _exportCenterCompareResult = MutableStateFlow<ChangelogCompareResult?>(null)
    val exportCenterCompareResult: StateFlow<ChangelogCompareResult?> = _exportCenterCompareResult.asStateFlow()

    private var rawLoadedBackupContent: String = ""
    private var compareJob: Job? = null
    private var analysisImportJob: Job? = null
    private var analysisExportJob: Job? = null
    private var metricsRefreshJob: Job? = null

    init {
        loadRecentSearches()
        _favoriteFlagNames.value = repository.getFavoriteFlagNames()
        _compareSearchHistory.value = repository.getCompareSearchHistory()
        loadGovernanceAndPreferences()
        loadInitialData()
        previewSourceAsync(isOld = true, source = CompareSource.BuiltIn)
        previewMultiSlotAsync("slot_1", CompareSource.BuiltIn)
        loadCompareHistoryAndLastSession()
        loadFlagAnalysisSavedData()
        loadChangelogAndVersionHistoryState()

        // Debounced Flags search trigger (250ms) backed by indexed MappingIndex
        viewModelScope.launch {
            _searchQuery
                .debounce(250)
                .distinctUntilChanged()
                .collectLatest { query ->
                    if (query.trim().isEmpty()) {
                        _searchResults.value = emptyList()
                        _isSearching.value = false
                    } else {
                        _isSearching.value = true
                        val results = repository.search(query)
                        _searchResults.value = results
                        _isSearching.value = false
                    }
                }
        }

        // Background computed stats + debounced search/filter/grouping for Flag Analysis (never runs on Main)
        viewModelScope.launch {
            val debouncedQueryFlow = _flagAnalysisSearchQuery.debounce(250).distinctUntilChanged()
            val searchOptionsFlow = combine(
                _flagAnalysisSearchMode,
                _flagAnalysisSubFlagsOnly,
                _flagAnalysisMappedOnly,
                _flagAnalysisSelectedOnly,
                _selectedAnalysisSubFlags
            ) { mode, subsOnly, mappedOnly, selOnly, selKeys ->
                SearchFilterOptionsTuple(mode, subsOnly, mappedOnly, selOnly, selKeys)
            }
            combine(
                _flagAnalysisState,
                debouncedQueryFlow,
                _flagAnalysisFilter,
                _originalStateFilter,
                _modifiedStateFilter,
                searchOptionsFlow
            ) { values ->
                @Suppress("UNCHECKED_CAST")
                val state = values[0] as ParsedBackupState?
                val query = values[1] as String
                val activeFilter = values[2] as FlagAnalysisFilter
                val origFilter = values[3] as OriginalStateFilter
                val modFilter = values[4] as ModifiedStateFilter
                val opts = values[5] as SearchFilterOptionsTuple
                AnalysisPipelineInputs(state, query, activeFilter, origFilter, modFilter, opts)
            }.collectLatest { inp ->
                val state = inp.state
                if (state == null) {
                    _flagAnalysisComputed.value = FlagAnalysisUiComputedState()
                    return@collectLatest
                }
                val computed = withContext(Dispatchers.Default) {
                    ensureActive()
                    val estBytes = FlagAnalysisEngine.estimateExportSizeBytes(state)
                    val stats = FlagAnalysisEngine.calculateDashboardStats(
                        flags = state.flags,
                        originalByteSize = state.byteSize,
                        estimatedExportBytes = estBytes
                    )
                    val displayItems = FlagAnalysisSearchEngine.filterAndClassifyFlags(
                        flags = state.flags,
                        query = inp.query,
                        filter = inp.activeFilter,
                        origFilter = inp.origFilter,
                        modFilter = inp.modFilter,
                        searchMode = inp.opts.searchMode,
                        subFlagsOnlySearch = inp.opts.subFlagsOnly,
                        mappedOnly = inp.opts.mappedOnly,
                        selectedOnly = inp.opts.selectedOnly,
                        selectedSubKeys = inp.opts.selectedSubKeys
                    )
                    ensureActive()
                    val filtered = displayItems.map { it.flag }
                    val grouped = filtered.groupBy { it.category }
                    val groupedDisplay = displayItems.groupBy { it.flag.category }
                    val counts = HashMap<String, CategoryCountsSummary>(grouped.size)
                    for ((cat, list) in grouped) {
                        var subTot = 0
                        var subEn = 0
                        var modCnt = 0
                        for (f in list) {
                            subTot += f.totalSubFlags
                            for (s in f.subFlags) {
                                if (s.isEnabled) subEn++
                                if (s.isModified) modCnt++
                            }
                        }
                        counts[cat] = CategoryCountsSummary(subTot, subEn, modCnt)
                    }
                    FlagAnalysisUiComputedState(
                        stats = stats,
                        filteredFlags = filtered,
                        categoryGroups = grouped,
                        categoryCounts = counts,
                        displayItems = displayItems,
                        categoryDisplayGroups = groupedDisplay
                    )
                }
                _flagAnalysisComputed.value = computed
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _currentTab.value = tab
    }

    fun selectToolTab(tab: ActiveToolTab) {
        _activeToolTab.value = tab
    }

    fun openDiagnostics() {
        _showDiagnosticsScreen.value = true
    }

    fun closeDiagnostics() {
        _showDiagnosticsScreen.value = false
    }

    fun cancelActiveOperation() {
        compareJob?.cancel(CancellationException("User cancelled"))
        analysisImportJob?.cancel(CancellationException("User cancelled"))
        analysisExportJob?.cancel(CancellationException("User cancelled"))
        _operationProgress.value?.jobId?.let { PerformanceDiagnosticsManager.cancelJob(it) }
        _operationProgress.value = OperationProgressState(
            isActive = false,
            stage = ProcessingStage.CANCELLED,
            toolId = _operationProgress.value?.toolId ?: "metatools",
            detail = "Operation cancelled",
            isCancelled = true
        )
    }

    fun dismissOperationProgress() {
        if (_operationProgress.value?.isActive != true) {
            _operationProgress.value = null
        }
    }

    fun clearRoomCacheAndMetrics() {
        viewModelScope.launch(Dispatchers.IO) {
            MappingIndexService.invalidateAll()
            val dao = com.example.data.db.MetaToolsDatabase.getInstance(getApplication()).metaToolsDao()
            dao.clearMappingSnapshot("BUILTIN")
            dao.clearMappingSnapshot("CUSTOM")
            PerformanceDiagnosticsManager.resetMetrics()
            _uiEvents.emit(UiEvent.ShowToast("Mapping cache and diagnostics cleared"))
        }
    }

    fun openSettings(
        target: SettingsRouteTarget = SettingsRouteTarget.ROOT,
        directEntry: Boolean = target != SettingsRouteTarget.ROOT
    ) {
        _settingsRouteTarget.value = target
        _settingsDirectEntry.value = directEntry
        _showSettingsSheet.value = true
    }

    fun closeSettings() {
        _showSettingsSheet.value = false
        _settingsRouteTarget.value = SettingsRouteTarget.ROOT
        _settingsDirectEntry.value = false
    }

    fun openSourceDialog() {
        _showSourceDialog.value = true
    }

    fun closeSourceDialog() {
        _showSourceDialog.value = false
    }

    fun onSearchQueryChanged(newQuery: String) {
        _searchQuery.value = newQuery
        flagsStudio.setSearchQuery(newQuery)
    }

    fun clearSearch() {
        _searchQuery.value = ""
        _searchResults.value = emptyList()
        flagsStudio.setSearchQuery("")
    }

    fun executeSearch(query: String) {
        _searchQuery.value = query
        flagsStudio.setSearchQuery(query)
        saveRecentSearch(query)
    }

    fun loadMoreCategoryFlags(categoryId: String, step: Int = 60) {
        val currentMap = _categoryDisplayLimits.value.toMutableMap()
        currentMap[categoryId] = (currentMap[categoryId] ?: 60) + step
        _categoryDisplayLimits.value = currentMap
    }

    fun toggleCategory(categoryId: String) {
        val current = _expandedCategories.value.toMutableSet()
        if (current.contains(categoryId)) {
            current.remove(categoryId)
        } else {
            current.add(categoryId)
            val limits = _categoryDisplayLimits.value
            if (!limits.containsKey(categoryId)) {
                _categoryDisplayLimits.value = limits + (categoryId to 60)
            }
            // Load flags for this category if not yet cached
            if (!_categoryFlagsMap.value.containsKey(categoryId)) {
                viewModelScope.launch {
                    val flags = repository.getFlagsForCategory(categoryId)
                    val map = _categoryFlagsMap.value.toMutableMap()
                    map[categoryId] = flags
                    _categoryFlagsMap.value = map
                }
            }
        }
        _expandedCategories.value = current
    }

    fun toggleFlagExpansion(flagCode: String) {
        val current = _expandedFlags.value.toMutableSet()
        if (current.contains(flagCode)) {
            current.remove(flagCode)
        } else {
            current.add(flagCode)
        }
        _expandedFlags.value = current
    }

    fun expandFlags(codes: Collection<String>) {
        if (codes.isEmpty()) return
        _expandedFlags.value = _expandedFlags.value + codes
    }

    fun collapseAllFlags() {
        _expandedFlags.value = emptySet()
    }

    /**
     * Copy actions strictly copy the exact raw value with zero formatting.
     */
    fun copyUniversalFlagName(flag: UniversalFlag) {
        copyToClipboard(flag.name, "Copied universal flag name: ${flag.name}")
    }

    fun copyUniversalFlagCode(flag: UniversalFlag) {
        copyToClipboard(flag.code, "Copied universal code: ${flag.code}")
    }

    fun copySubFlagName(subFlag: SubFlag) {
        copyToClipboard(subFlag.name, "Copied sub-flag name: ${subFlag.name}")
    }

    fun copySubFlagCode(subFlag: SubFlag) {
        copyToClipboard(subFlag.code, "Copied sub-flag code: ${subFlag.code}")
    }

    private fun copyToClipboard(text: String, message: String) {
        val clipboard = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("MetaConfig", text)
        clipboard.setPrimaryClip(clip)
        viewModelScope.launch {
            _uiEvents.emit(UiEvent.ShowToast("Copied to clipboard"))
        }
    }

    fun shareUniversalFlag(flag: UniversalFlag) {
        val shareText = "${flag.name} (${flag.code})"
        viewModelScope.launch {
            _uiEvents.emit(UiEvent.ShareText(shareText, "Share Universal Flag"))
        }
    }

    fun shareSubFlag(subFlag: SubFlag) {
        val shareText = "${subFlag.name} (${subFlag.code})"
        viewModelScope.launch {
            _uiEvents.emit(UiEvent.ShareText(shareText, "Share Sub-Flag"))
        }
    }

    fun shareCombinedFlag(flag: UniversalFlag) {
        val builder = StringBuilder()
        builder.append(flag.code).append(":").append(flag.name)
        for (sub in flag.subFlags) {
            builder.append(":").append(sub.code).append(":").append(sub.name)
        }
        viewModelScope.launch {
            _uiEvents.emit(UiEvent.ShareText(builder.toString(), "Share MetaConfig Entry"))
        }
    }

    fun importCustomMapping(uri: Uri, displayName: String) {
        viewModelScope.launch {
            _isLoading.value = true
            when (val result = repository.importCustomMapping(uri, displayName)) {
                is MappingResult.Success -> {
                    refreshData(result.source)
                    _uiEvents.emit(UiEvent.ShowToast("Imported mapping: ${result.source.name} (${result.source.totalFlags} flags)"))
                }
                is MappingResult.Error -> {
                    _isLoading.value = false
                    _uiEvents.emit(UiEvent.ShowToast(result.message))
                }
            }
        }
    }

    fun restoreBuiltInMapping() {
        viewModelScope.launch {
            _isLoading.value = true
            when (val result = repository.restoreBuiltInMapping()) {
                is MappingResult.Success -> {
                    refreshData(result.source)
                    _uiEvents.emit(UiEvent.ShowToast("Restored built-in mapping Askxtylishh.json"))
                }
                is MappingResult.Error -> {
                    _isLoading.value = false
                    _uiEvents.emit(UiEvent.ShowToast(result.message))
                }
            }
        }
    }

    fun switchToCustomMapping() {
        viewModelScope.launch {
            _isLoading.value = true
            when (val result = repository.switchToCustomMapping()) {
                is MappingResult.Success -> {
                    refreshData(result.source)
                    _uiEvents.emit(UiEvent.ShowToast("Switched to custom mapping"))
                }
                is MappingResult.Error -> {
                    _isLoading.value = false
                    _uiEvents.emit(UiEvent.ShowToast(result.message))
                }
            }
        }
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            _isLoading.value = true
            val source = repository.getActiveMappingSource()
            _hasCustomMapping.value = repository.hasCustomMappingAvailable()
            refreshData(source)
        }
    }

    private suspend fun refreshData(source: MappingSource) {
        _mappingSource.value = source
        _categories.value = repository.getCategories()
        _hasCustomMapping.value = repository.hasCustomMappingAvailable()
        _categoryFlagsMap.value = emptyMap()
        _expandedCategories.value = emptySet()
        _expandedFlags.value = emptySet()
        _availableCompareSources.value = repository.getAvailableCompareSources()
        _isMergedMappingActive.value = MappingMergeStorage.isMergedMappingActive(getApplication())
        _mergeHistory.value = MappingMergeStorage.loadHistory(getApplication())
        _mergeSnapshots.value = MappingMergeStorage.listSnapshots(getApplication())
        flagsStudio.onMappingReloaded(repository.getAllFlags())
        _isLoading.value = false
    }

    // ==================== PART A: MERGE MAPPING WORKFLOW ====================

    fun openMergeMappingDialog() {
        _mergeHistory.value = MappingMergeStorage.loadHistory(getApplication())
        _mergeSnapshots.value = MappingMergeStorage.listSnapshots(getApplication())
        _isMergedMappingActive.value = MappingMergeStorage.isMergedMappingActive(getApplication())
        _showMergeMappingDialog.value = true
    }

    fun closeMergeMappingDialog() {
        _showMergeMappingDialog.value = false
    }

    fun clearMergePreview() {
        _mergePreviewReport.value = null
        _lastMergeResult.value = null
        _mergeSearchQuery.value = ""
        _mergeDiffFilter.value = null
        _mergeCategoryFilter.value = null
    }

    fun inspectMergeMappingFromUri(uri: Uri, displayName: String) {
        viewModelScope.launch {
            _isMergingMapping.value = true
            _lastMergeResult.value = null
            try {
                val report = withContext(Dispatchers.IO) {
                    val baseFlags = repository.getAllFlags()
                    val baseSource = repository.getActiveMappingSource()
                    val stream = getApplication<Application>().contentResolver.openInputStream(uri)
                        ?: throw IllegalArgumentException("Unable to open selected mapping file")
                    stream.use { input ->
                        MappingMergeEngine.analyzeMergeFromStream(
                            inputStream = input,
                            incomingName = displayName,
                            knownByteSize = -1L,
                            baseFlags = baseFlags,
                            baseSourceName = baseSource.name,
                            baseIsCustom = baseSource.isCustom
                        )
                    }
                }
                _mergePreviewReport.value = report
                _mergeDiffFilter.value = null
                _mergeCategoryFilter.value = null
                if (!report.isValid) {
                    _uiEvents.emit(UiEvent.ShowToast(report.validationError ?: "Invalid mapping file"))
                }
            } catch (e: Exception) {
                _uiEvents.emit(UiEvent.ShowToast("Failed to inspect mapping: ${e.localizedMessage ?: "Read error"}"))
            } finally {
                _isMergingMapping.value = false
            }
        }
    }

    fun inspectMergeMappingFromText(rawJson: String, sourceLabel: String = "Pasted Mapping") {
        viewModelScope.launch {
            _isMergingMapping.value = true
            _lastMergeResult.value = null
            try {
                val report = withContext(Dispatchers.Default) {
                    val baseFlags = repository.getAllFlags()
                    val baseSource = repository.getActiveMappingSource()
                    MappingMergeEngine.analyzeMergeFromText(
                        rawJson = rawJson,
                        incomingName = sourceLabel,
                        baseFlags = baseFlags,
                        baseSourceName = baseSource.name,
                        baseIsCustom = baseSource.isCustom
                    )
                }
                _mergePreviewReport.value = report
                _mergeDiffFilter.value = null
                _mergeCategoryFilter.value = null
                if (!report.isValid) {
                    _uiEvents.emit(UiEvent.ShowToast(report.validationError ?: "Invalid pasted mapping"))
                }
            } finally {
                _isMergingMapping.value = false
            }
        }
    }

    fun setMergeMode(mode: MergeExecutionMode) {
        _mergeMode.value = mode
        val current = _mergePreviewReport.value ?: return
        val updatedEntries = current.entries.map { entry ->
            if (!entry.isSelectable) entry
            else {
                val defaultSelected = when (mode) {
                    MergeExecutionMode.FULL_ADDITIVE ->
                        entry.diffKind == MergeDiffKind.NEW_UNIVERSAL || entry.diffKind == MergeDiffKind.NEW_SUBFLAG
                    MergeExecutionMode.NEW_FLAGS_ONLY ->
                        entry.diffKind == MergeDiffKind.NEW_UNIVERSAL
                    MergeExecutionMode.NEW_SUBFLAGS_ONLY ->
                        entry.diffKind == MergeDiffKind.NEW_SUBFLAG
                    MergeExecutionMode.UPDATE_METADATA ->
                        entry.diffKind == MergeDiffKind.NEW_UNIVERSAL ||
                            entry.diffKind == MergeDiffKind.NEW_SUBFLAG ||
                            entry.diffKind == MergeDiffKind.UPDATED_UNIVERSAL ||
                            entry.diffKind == MergeDiffKind.UPDATED_SUBFLAG
                    MergeExecutionMode.STRICT_CONFIRMED_SYNC ->
                        entry.diffKind != MergeDiffKind.UNCHANGED &&
                            entry.diffKind != MergeDiffKind.DUPLICATE &&
                            entry.diffKind != MergeDiffKind.INVALID &&
                            entry.diffKind != MergeDiffKind.SKIPPED
                }
                entry.copy(isSelected = defaultSelected)
            }
        }
        _mergePreviewReport.value = current.copy(entries = updatedEntries)
    }

    fun setMergeConflictResolution(resolution: MergeConflictResolution) {
        _mergeConflictResolution.value = resolution
    }

    fun setMergeSearchQuery(query: String) {
        _mergeSearchQuery.value = query
    }

    fun setMergeDiffFilter(kind: MergeDiffKind?) {
        _mergeDiffFilter.value = kind
    }

    fun setMergeCategoryFilter(category: String?) {
        _mergeCategoryFilter.value = category
    }

    fun toggleMergePreviewEntry(entryId: String) {
        val current = _mergePreviewReport.value ?: return
        val updated = current.entries.map { entry ->
            if (entry.id == entryId && entry.isSelectable) {
                entry.copy(isSelected = !entry.isSelected)
            } else {
                entry
            }
        }
        _mergePreviewReport.value = current.copy(entries = updated)
    }

    fun selectMergeEntries(kind: MergeDiffKind?, category: String?, select: Boolean) {
        val current = _mergePreviewReport.value ?: return
        val q = _mergeSearchQuery.value.trim()
        val updated = current.entries.map { entry ->
            if (!entry.isSelectable) {
                entry
            } else {
                val matchesKind = kind == null || entry.diffKind == kind
                val matchesCat = category == null || entry.category.equals(category, ignoreCase = true)
                val matchesQuery = q.isEmpty() ||
                    entry.universalCode.contains(q, ignoreCase = true) ||
                    entry.universalName.contains(q, ignoreCase = true) ||
                    (entry.subCode?.contains(q, ignoreCase = true) == true) ||
                    (entry.subName?.contains(q, ignoreCase = true) == true) ||
                    entry.category.contains(q, ignoreCase = true)
                if (matchesKind && matchesCat && matchesQuery) entry.copy(isSelected = select) else entry
            }
        }
        _mergePreviewReport.value = current.copy(entries = updated)
    }

    fun executeMergeMapping() {
        val preview = _mergePreviewReport.value ?: return
        if (!preview.isValid) {
            viewModelScope.launch { _uiEvents.emit(UiEvent.ShowToast("Cannot merge an invalid mapping file")) }
            return
        }
        viewModelScope.launch {
            _isMergingMapping.value = true
            try {
                val (result, updatedSource) = repository.executeTransactionalMerge(
                    preview = preview,
                    mode = _mergeMode.value,
                    conflictResolution = _mergeConflictResolution.value
                )
                _lastMergeResult.value = result
                if (result.success && updatedSource != null) {
                    refreshData(updatedSource)
                    _uiEvents.emit(UiEvent.ShowToast("Mapping Merged Successfully!"))
                } else {
                    _uiEvents.emit(UiEvent.ShowToast(result.message))
                }
            } finally {
                _isMergingMapping.value = false
            }
        }
    }

    fun restorePreMergeSnapshot(snapshotId: String) {
        viewModelScope.launch {
            _isMergingMapping.value = true
            try {
                when (val res = repository.restorePreMergeSnapshot(snapshotId)) {
                    is MappingResult.Success -> {
                        refreshData(res.source)
                        _lastMergeResult.value = null
                        _uiEvents.emit(UiEvent.ShowToast("Restored pre-merge snapshot (${res.source.totalFlags} flags)"))
                    }
                    is MappingResult.Error -> {
                        _uiEvents.emit(UiEvent.ShowToast(res.message))
                    }
                }
            } finally {
                _isMergingMapping.value = false
            }
        }
    }

    fun clearMergeSnapshotsAndHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            val count = MappingMergeStorage.deleteAllSnapshotsAndHistory(getApplication())
            _mergeHistory.value = emptyList()
            _mergeSnapshots.value = emptyList()
            _uiEvents.emit(UiEvent.ShowToast("Cleared $count merge snapshot/history file(s)"))
        }
    }

    private fun loadRecentSearches() {
        val saved = prefs.getStringSet("recent_searches", emptySet()) ?: emptySet()
        _recentSearches.value = saved.toList().take(10)
    }

    private fun saveRecentSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        val current = _recentSearches.value.toMutableList()
        current.remove(trimmed)
        current.add(0, trimmed)
        val updated = current.take(10)
        _recentSearches.value = updated
        prefs.edit().putStringSet("recent_searches", updated.toSet()).apply()
    }

    fun clearRecentSearches() {
        _recentSearches.value = emptyList()
        prefs.edit().remove("recent_searches").apply()
        viewModelScope.launch {
            _uiEvents.emit(UiEvent.ShowToast("Search history cleared"))
        }
    }

    // Comparison actions
    fun refreshAvailableCompareSources() {
        viewModelScope.launch {
            _availableCompareSources.value = repository.getAvailableCompareSources()
            _compareHistory.value = repository.loadCompareHistoryList()
            if (_oldSourcePreview.value == null) {
                previewSourceAsync(isOld = true, source = _oldCompareSource.value)
            }
        }
    }

    private fun loadCompareHistoryAndLastSession() {
        viewModelScope.launch {
            val history = repository.loadCompareHistoryList()
            _compareHistory.value = history
            if (_comparisonReport.value == null && history.isNotEmpty()) {
                val restored = repository.loadLastComparisonSnapshot()
                if (restored != null) {
                    _comparisonReport.value = restored
                    rebuildSearchIndexAsync(restored)
                    rebuildGovernanceAsync(restored)
                }
            }
        }
    }

    private fun rebuildSearchIndexAsync(report: ComparisonReport) {
        viewModelScope.launch(Dispatchers.Default) {
            _compareSearchIndex.value = MappingIntelligenceAnalyzer.buildSearchIndex(report)
        }
    }

    private fun previewSourceAsync(isOld: Boolean, source: CompareSource?) {
        if (source == null) {
            if (isOld) _oldSourcePreview.value = null else _newSourcePreview.value = null
            return
        }
        viewModelScope.launch {
            try {
                val diag = repository.loadDiagnosticsFromSource(source)
                val info = MappingDiagnosticsParser.toSourcePreview(diag)
                if (isOld) _oldSourcePreview.value = info else _newSourcePreview.value = info
            } catch (e: Exception) {
                val errorInfo = SourcePreviewInfo(
                    sourceName = source.getLabel(),
                    isValid = false,
                    validationMessage = e.localizedMessage ?: "Failed to read source",
                    universalFlagCount = 0,
                    subFlagCount = 0,
                    byteSize = 0L,
                    duplicateCount = 0,
                    invalidCount = 0,
                    previewEntries = emptyList()
                )
                if (isOld) _oldSourcePreview.value = errorInfo else _newSourcePreview.value = errorInfo
            }
        }
    }

    fun setOldCompareSource(source: CompareSource) {
        _oldCompareSource.value = source
        previewSourceAsync(isOld = true, source = source)
    }

    fun setNewCompareSource(source: CompareSource) {
        _newCompareSource.value = source
        previewSourceAsync(isOld = false, source = source)
    }

    fun setOldCompareSourceFromUri(uri: Uri, displayName: String) {
        val src = CompareSource.DeviceFile(uri, displayName)
        _oldCompareSource.value = src
        previewSourceAsync(isOld = true, source = src)
    }

    fun setNewCompareSourceFromUri(uri: Uri, displayName: String) {
        val src = CompareSource.DeviceFile(uri, displayName)
        _newCompareSource.value = src
        previewSourceAsync(isOld = false, source = src)
    }

    fun setOldCompareSourceFromPaste(rawJson: String, name: String) {
        val label = name.trim().ifEmpty { "Old Pasted Mapping" }
        val src = CompareSource.PastedJson(rawJson, label)
        _oldCompareSource.value = src
        previewSourceAsync(isOld = true, source = src)
    }

    fun setNewCompareSourceFromPaste(rawJson: String, name: String) {
        val label = name.trim().ifEmpty { "New Pasted Mapping" }
        val src = CompareSource.PastedJson(rawJson, label)
        _newCompareSource.value = src
        previewSourceAsync(isOld = false, source = src)
    }

    fun clearNewCompareSource() {
        _newCompareSource.value = null
        _newSourcePreview.value = null
    }

    fun swapCompareSources() {
        val currentOld = _oldCompareSource.value
        val currentNew = _newCompareSource.value
        val currentOldPreview = _oldSourcePreview.value
        val currentNewPreview = _newSourcePreview.value
        if (currentNew != null) {
            _oldCompareSource.value = currentNew
            _newCompareSource.value = currentOld
            _oldSourcePreview.value = currentNewPreview
            _newSourcePreview.value = currentOldPreview
        }
    }

    fun runComparison() {
        val old = _oldCompareSource.value
        val new = _newCompareSource.value
        if (new == null) {
            viewModelScope.launch {
                _uiEvents.emit(UiEvent.ShowToast("Please select a New Mapping file to compare"))
            }
            return
        }
        compareJob?.cancel(CancellationException("Replaced by new comparison"))
        val jobId = PerformanceDiagnosticsManager.startJob(
            toolId = "mapping_compare",
            title = "Compare ${old.getLabel()} vs ${new.getLabel()}",
            stage = ProcessingStage.COMPARING_FILES
        )
        compareJob = viewModelScope.launch {
            _isComparing.value = true
            _operationProgress.value = OperationProgressState(
                isActive = true,
                stage = ProcessingStage.COMPARING_FILES,
                toolId = "mapping_compare",
                detail = "Streaming & comparing mappings...",
                jobId = jobId
            )
            try {
                val rawReport = PerformanceDiagnosticsManager.measureStage(
                    toolId = "mapping_compare",
                    stage = ProcessingStage.COMPARING_FILES,
                    itemCountProvider = { it.catalogFlags.size }
                ) {
                    repository.compareMappings(old, new)
                }
                ensureActive()
                unfilteredComparisonReport = rawReport
                val report = withContext(Dispatchers.Default) {
                    MappingChangelogEngine.applyComparisonFilters(rawReport, _comparisonFilterConfig.value)
                }
                _comparisonReport.value = report
                _multiFileReport.value = null
                _sessionDiffReport.value = null
                _selectedResultKeys.value = emptySet()
                _selectedSubFlagKeys.value = emptySet()
                _activeResultSection.value = CompareResultSection.OVERVIEW
                _compareSectionTab.value = CompareSectionTab.CHANGES
                _compareFilterTab.value = CompareFilterTab.ALL
                _compareQuickFilter.value = CompareQuickFilter.ALL
                rebuildSearchIndexAsync(report)
                rebuildGovernanceAsync(report)
                refreshChangelogAndAnalyticsAsync(report, resetUndo = true)
                repository.saveComparisonToHistory(report)
                _compareHistory.value = repository.loadCompareHistoryList()
                PerformanceDiagnosticsManager.finishJob(jobId, success = true)
                _operationProgress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.COMPLETED,
                    toolId = "mapping_compare",
                    detail = "Compared ${report.catalogFlags.size} flags",
                    progress = 1f
                )
                _uiEvents.emit(
                    UiEvent.ShowToast(
                        "Comparison complete: +${report.totalNewCount} new, -${report.totalRemovedCount} removed, ~${report.totalUpdatedCount} updated"
                    )
                )
            } catch (ce: CancellationException) {
                PerformanceDiagnosticsManager.finishJob(jobId, success = false, cancelled = true)
                _operationProgress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.CANCELLED,
                    toolId = "mapping_compare",
                    detail = "Comparison cancelled",
                    isCancelled = true
                )
            } catch (e: Exception) {
                PerformanceDiagnosticsManager.recordFailure("mapping_compare", ProcessingStage.COMPARING_FILES, e)
                PerformanceDiagnosticsManager.finishJob(jobId, success = false)
                _operationProgress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.FAILED,
                    toolId = "mapping_compare",
                    detail = "Comparison failed",
                    errorMessage = e.message
                )
                _uiEvents.emit(UiEvent.ShowToast("Comparison failed: ${e.message}"))
            } finally {
                _isComparing.value = false
            }
        }
        compareJob?.let { PerformanceDiagnosticsManager.attachJobHandle(jobId, it) }
    }

    // 3-File & Multi-File Comparison Management
    fun setCompareMode(mode: CompareMode) {
        _compareMode.value = mode
    }

    fun addMultiCompareSlot() {
        val list = _multiCompareSlots.value
        if (list.size >= 8) return
        val nextNum = list.size + 1
        _multiCompareSlots.value = list + CompareSourceSlot(
            id = "slot_${System.currentTimeMillis()}_$nextNum",
            label = "Mapping #$nextNum"
        )
    }

    fun removeMultiCompareSlot(slotId: String) {
        val list = _multiCompareSlots.value
        if (list.size <= 2) return
        _multiCompareSlots.value = list.filterNot { it.id == slotId }.mapIndexed { idx, slot ->
            val defaultPrefix = if (idx == 0) "Mapping #1 (Baseline)" else "Mapping #${idx + 1}"
            slot.copy(label = defaultPrefix)
        }
    }

    fun setMultiSlotSource(slotId: String, source: CompareSource) {
        _multiCompareSlots.value = _multiCompareSlots.value.map { slot ->
            if (slot.id == slotId) slot.copy(source = source) else slot
        }
        previewMultiSlotAsync(slotId, source)
    }

    fun setMultiSlotFromUri(slotId: String, uri: Uri, displayName: String) {
        setMultiSlotSource(slotId, CompareSource.DeviceFile(uri, displayName))
    }

    fun setMultiSlotFromPaste(slotId: String, rawJson: String, name: String) {
        val label = name.trim().ifEmpty { "Pasted Mapping" }
        setMultiSlotSource(slotId, CompareSource.PastedJson(rawJson, label))
    }

    private fun previewMultiSlotAsync(slotId: String, source: CompareSource?) {
        if (source == null) return
        viewModelScope.launch {
            val preview = try {
                val diag = repository.loadDiagnosticsFromSource(source)
                MappingDiagnosticsParser.toSourcePreview(diag)
            } catch (e: Exception) {
                SourcePreviewInfo(
                    sourceName = source.getLabel(),
                    isValid = false,
                    validationMessage = e.localizedMessage ?: "Failed to read source",
                    universalFlagCount = 0,
                    subFlagCount = 0,
                    byteSize = 0L,
                    duplicateCount = 0,
                    invalidCount = 0,
                    previewEntries = emptyList()
                )
            }
            _multiCompareSlots.value = _multiCompareSlots.value.map { slot ->
                if (slot.id == slotId) slot.copy(preview = preview) else slot
            }
        }
    }

    fun runMultiFileComparison() {
        val selectedSources = _multiCompareSlots.value.mapNotNull { it.source }
        if (selectedSources.size < 2) {
            viewModelScope.launch {
                _uiEvents.emit(UiEvent.ShowToast("Select at least 2 mapping files in Multi-File mode"))
            }
            return
        }
        viewModelScope.launch {
            _isComparing.value = true
            try {
                val multiReport = repository.compareMultipleMappings(selectedSources)
                _multiFileReport.value = multiReport
                _sessionDiffReport.value = null
                _selectedResultKeys.value = emptySet()
                multiReport.baselineVsLatestReport?.let { baseRep ->
                    _comparisonReport.value = baseRep
                    rebuildSearchIndexAsync(baseRep)
                    rebuildGovernanceAsync(baseRep)
                }
                _activeResultSection.value = CompareResultSection.OVERVIEW
                _uiEvents.emit(
                    UiEvent.ShowToast(
                        "Compared ${multiReport.sourceNames.size} mappings: ${multiReport.uniqueFlagsTotal} unique flags, ${multiReport.onlyInOneFileCount} single-file only"
                    )
                )
            } catch (e: Exception) {
                _uiEvents.emit(UiEvent.ShowToast("Multi-file compare failed: ${e.message}"))
            } finally {
                _isComparing.value = false
            }
        }
    }

    fun compareTwoHistorySessions(recordA: CompareHistoryRecord, recordB: CompareHistoryRecord) {
        viewModelScope.launch {
            _isComparing.value = true
            try {
                val repA = repository.loadComparisonHistorySnapshot(recordA.id)
                val repB = repository.loadComparisonHistorySnapshot(recordB.id)
                if (repA == null || repB == null) {
                    _uiEvents.emit(UiEvent.ShowToast("One or both saved session snapshots are unavailable"))
                    return@launch
                }
                val diff = MappingIntelligenceAnalyzer.compareHistorySessions(
                    sessionALabel = "${recordA.oldSourceName} → ${recordA.newSourceName}",
                    reportA = repA,
                    sessionBLabel = "${recordB.oldSourceName} → ${recordB.newSourceName}",
                    reportB = repB
                )
                _sessionDiffReport.value = diff
                _comparisonReport.value = repB
                rebuildSearchIndexAsync(repB)
                rebuildGovernanceAsync(repB)
                _activeResultSection.value = CompareResultSection.OVERVIEW
                _uiEvents.emit(
                    UiEvent.ShowToast(
                        "Compared sessions: ${diff.newlyAppearedInB.size} newly appeared, ${diff.disappearedInB.size} disappeared"
                    )
                )
            } finally {
                _isComparing.value = false
            }
        }
    }

    fun clearComparison() {
        unfilteredComparisonReport = null
        _comparisonReport.value = null
        _multiFileReport.value = null
        _sessionDiffReport.value = null
        _governanceAudit.value = null
        _growthForecast.value = null
        _analyticsMetrics.value = null
        _currentChangelogDoc.value = null
        _changelogRawText.value = ""
        changelogUndoStack.clear()
        changelogRedoStack.clear()
        _canUndoChangelog.value = false
        _canRedoChangelog.value = false
        _bulkCategoryValidation.value = emptyList()
        _compareSearchIndex.value = null
        _compareSearchQuery.value = ""
        _compareFilterTab.value = CompareFilterTab.ALL
        _compareQuickFilter.value = CompareQuickFilter.ALL
        _compareSectionTab.value = CompareSectionTab.CHANGES
        _activeResultSection.value = CompareResultSection.OVERVIEW
        _catalogCategoryFilter.value = "See All Flags"
        _selectedCatalogCategories.value = emptySet()
        _namespaceFilter.value = "All"
        _exactSubflagCountFilter.value = null
        _onlyInOneMappingFilter.value = false
        _favoritesOnlyFilter.value = false
        _selectedResultKeys.value = emptySet()
        _selectedSubFlagKeys.value = emptySet()
    }

    fun refreshAndReindexComparison() {
        val currentReport = _comparisonReport.value ?: return
        viewModelScope.launch {
            _isComparing.value = true
            try {
                if (_compareMode.value == CompareMode.MULTI_FILE && _multiFileReport.value != null) {
                    val selectedSources = _multiCompareSlots.value.mapNotNull { it.source }
                    if (selectedSources.size >= 2) {
                        val multi = repository.compareMultipleMappings(selectedSources)
                        _multiFileReport.value = multi
                        multi.baselineVsLatestReport?.let {
                            _comparisonReport.value = it
                            rebuildSearchIndexAsync(it)
                        }
                        _uiEvents.emit(UiEvent.ShowToast("Re-indexed ${multi.sourceNames.size} mappings"))
                        return@launch
                    }
                }
                if (_newCompareSource.value != null) {
                    val refreshed = repository.compareMappings(_oldCompareSource.value, _newCompareSource.value!!)
                    _comparisonReport.value = refreshed
                    rebuildSearchIndexAsync(refreshed)
                    _uiEvents.emit(UiEvent.ShowToast("Re-indexed ${refreshed.catalogFlags.size} flags"))
                } else {
                    rebuildSearchIndexAsync(currentReport)
                    _uiEvents.emit(UiEvent.ShowToast("Rebuilt search index (${currentReport.catalogFlags.size} flags)"))
                }
            } catch (e: Exception) {
                _uiEvents.emit(UiEvent.ShowToast("Refresh failed: ${e.message}"))
            } finally {
                _isComparing.value = false
            }
        }
    }

    fun setActiveResultSection(section: CompareResultSection) {
        _activeResultSection.value = section
        when (section) {
            CompareResultSection.COMPLETE_CATALOG -> _compareSectionTab.value = CompareSectionTab.CATALOG
            CompareResultSection.NEW_FLAGS -> {
                _compareSectionTab.value = CompareSectionTab.CHANGES
                _compareFilterTab.value = CompareFilterTab.NEW
            }
            CompareResultSection.REMOVED_FLAGS -> {
                _compareSectionTab.value = CompareSectionTab.CHANGES
                _compareFilterTab.value = CompareFilterTab.REMOVED
            }
            CompareResultSection.UPDATED_FLAGS -> {
                _compareSectionTab.value = CompareSectionTab.CHANGES
                _compareFilterTab.value = CompareFilterTab.UPDATED
            }
            CompareResultSection.UNCHANGED_FLAGS -> {
                _compareSectionTab.value = CompareSectionTab.CHANGES
                _compareFilterTab.value = CompareFilterTab.UNCHANGED
            }
            CompareResultSection.CATEGORIES -> _compareSectionTab.value = CompareSectionTab.ANALYTICS
            CompareResultSection.MAPPING_HEALTH -> _compareSectionTab.value = CompareSectionTab.HEALTH
            else -> _compareSectionTab.value = CompareSectionTab.CHANGES
        }
    }

    fun setCompareSectionTab(tab: CompareSectionTab) {
        _compareSectionTab.value = tab
    }

    fun setCompareFilterTab(tab: CompareFilterTab) {
        _compareFilterTab.value = tab
        _compareQuickFilter.value = when (tab) {
            CompareFilterTab.ALL -> CompareQuickFilter.ALL
            CompareFilterTab.NEW -> CompareQuickFilter.NEW
            CompareFilterTab.REMOVED -> CompareQuickFilter.REMOVED
            CompareFilterTab.UPDATED -> CompareQuickFilter.UPDATED
            CompareFilterTab.UNCHANGED -> CompareQuickFilter.UNCHANGED
        }
    }

    fun setCompareQuickFilter(filter: CompareQuickFilter) {
        _compareQuickFilter.value = filter
        _compareFilterTab.value = when (filter) {
            CompareQuickFilter.NEW -> CompareFilterTab.NEW
            CompareQuickFilter.REMOVED -> CompareFilterTab.REMOVED
            CompareQuickFilter.UPDATED -> CompareFilterTab.UPDATED
            CompareQuickFilter.UNCHANGED -> CompareFilterTab.UNCHANGED
            else -> CompareFilterTab.ALL
        }
        persistCurrentFilterPreferences()
    }

    fun onCompareSearchQueryChanged(query: String) {
        _compareSearchQuery.value = query
    }

    fun commitCompareSearchToHistory(query: String = _compareSearchQuery.value) {
        val trimmed = query.trim()
        if (trimmed.isNotEmpty()) {
            _compareSearchHistory.value = repository.saveCompareSearchQuery(trimmed)
        }
    }

    fun clearCompareSearch() {
        _compareSearchQuery.value = ""
    }

    fun clearCompareSearchHistory() {
        repository.clearCompareSearchHistory()
        _compareSearchHistory.value = emptyList()
    }

    fun setCatalogCategoryFilter(category: String) {
        _catalogCategoryFilter.value = category
        _selectedCatalogCategories.value = if (category == "See All Flags") emptySet() else setOf(category)
        persistCurrentFilterPreferences()
    }

    fun toggleCatalogCategorySelection(category: String) {
        if (category == "See All Flags") {
            _selectedCatalogCategories.value = emptySet()
            _catalogCategoryFilter.value = "See All Flags"
            persistCurrentFilterPreferences()
            return
        }
        val next = _selectedCatalogCategories.value.toMutableSet()
        if (!next.add(category)) {
            next.remove(category)
        }
        _selectedCatalogCategories.value = next
        _catalogCategoryFilter.value = when (next.size) {
            0 -> "See All Flags"
            1 -> next.first()
            else -> "${next.size} Categories"
        }
        persistCurrentFilterPreferences()
    }

    fun clearCatalogCategoryFilters() {
        _selectedCatalogCategories.value = emptySet()
        _catalogCategoryFilter.value = "See All Flags"
        persistCurrentFilterPreferences()
    }

    fun setNamespaceFilter(prefix: String) {
        _namespaceFilter.value = prefix
        persistCurrentFilterPreferences()
    }

    fun setExactSubflagCountFilter(count: Int?) {
        _exactSubflagCountFilter.value = count
    }

    fun setOnlyInOneMappingFilter(enabled: Boolean) {
        _onlyInOneMappingFilter.value = enabled
        persistCurrentFilterPreferences()
    }

    fun setFavoritesOnlyFilter(enabled: Boolean) {
        _favoritesOnlyFilter.value = enabled
        persistCurrentFilterPreferences()
    }

    fun toggleFavoriteFlag(flagName: String) {
        val updated = repository.toggleFavoriteFlag(flagName)
        _favoriteFlagNames.value = updated
        viewModelScope.launch {
            val isNowFav = updated.contains(flagName)
            _uiEvents.emit(UiEvent.ShowToast(if (isNowFav) "Pinned $flagName to Favorites" else "Removed $flagName from Favorites"))
        }
    }

    fun setCatalogDisplayMode(mode: CatalogDisplayMode) {
        _catalogDisplayMode.value = mode
        persistCurrentFilterPreferences()
    }

    fun toggleExpandAllCatalogCategories() {
        _expandAllCatalogCategories.value = !_expandAllCatalogCategories.value
        persistCurrentFilterPreferences()
    }

    fun toggleResultSelection(flagName: String) {
        val next = _selectedResultKeys.value.toMutableSet()
        if (!next.add(flagName)) {
            next.remove(flagName)
        }
        _selectedResultKeys.value = next
    }

    fun selectResultKeys(keys: Collection<String>) {
        _selectedResultKeys.value = _selectedResultKeys.value + keys
    }

    fun clearResultSelection() {
        _selectedResultKeys.value = emptySet()
    }

    fun bulkCopySelected(report: ComparisonReport) {
        val selected = _selectedResultKeys.value
        if (selected.isEmpty()) return
        val items = report.catalogFlags.filter { selected.contains(it.name) }
        val text = MappingIntelligenceAnalyzer.generateCatalogListExport(
            title = "Selected Flags (${items.size})",
            items = items,
            format = ExportFileFormat.TXT
        )
        copyToClipboard(text, "Copied ${items.size} selected flags")
    }

    fun copyAllFlagsInCategory(report: ComparisonReport, categoryName: String) {
        val items = report.catalogFlags.filter { it.category == categoryName }
        val text = MappingIntelligenceAnalyzer.generateCatalogListExport(
            title = "Category: $categoryName",
            items = items,
            format = ExportFileFormat.TXT
        )
        copyToClipboard(text, "Copied ${items.size} flags from $categoryName")
    }

    fun setCatalogSortOption(sort: CatalogSortOption) {
        _catalogSortOption.value = sort
        persistCurrentFilterPreferences()
    }

    fun setCatalogScopeFilter(scope: CatalogScopeFilter) {
        _catalogScopeFilter.value = scope
        persistCurrentFilterPreferences()
    }

    fun openFlagDetail(item: CatalogFlagItem) {
        _selectedCatalogFlagDetail.value = item
    }

    fun openFlagDetailByName(flagName: String) {
        val report = _comparisonReport.value ?: return
        val match = _compareSearchIndex.value?.byName?.get(flagName)
            ?: report.catalogFlags.firstOrNull { it.name == flagName }
        if (match != null) {
            _selectedCatalogFlagDetail.value = match
        }
    }

    fun closeFlagDetail() {
        _selectedCatalogFlagDetail.value = null
    }

    fun loadHistorySession(record: CompareHistoryRecord) {
        viewModelScope.launch {
            _isComparing.value = true
            try {
                val restored = repository.loadComparisonHistorySnapshot(record.id)
                if (restored != null) {
                    unfilteredComparisonReport = restored
                    _comparisonReport.value = restored
                    _multiFileReport.value = null
                    _sessionDiffReport.value = null
                    _activeResultSection.value = CompareResultSection.OVERVIEW
                    _compareSectionTab.value = CompareSectionTab.CHANGES
                    _compareFilterTab.value = CompareFilterTab.ALL
                    _compareQuickFilter.value = CompareQuickFilter.ALL
                    rebuildSearchIndexAsync(restored)
                    rebuildGovernanceAsync(restored)
                    refreshChangelogAndAnalyticsAsync(restored, resetUndo = true)
                    _uiEvents.emit(UiEvent.ShowToast("Loaded saved comparison: ${record.oldSourceName} vs ${record.newSourceName}"))
                } else {
                    _uiEvents.emit(UiEvent.ShowToast("Snapshot file unavailable for this history entry"))
                }
            } finally {
                _isComparing.value = false
            }
        }
    }

    fun deleteHistorySession(id: String) {
        viewModelScope.launch {
            _compareHistory.value = repository.deleteComparisonHistoryItem(id)
            _uiEvents.emit(UiEvent.ShowToast("Removed history entry"))
        }
    }

    fun clearAllCompareHistory() {
        viewModelScope.launch {
            repository.clearAllComparisonHistory()
            _compareHistory.value = emptyList()
            _uiEvents.emit(UiEvent.ShowToast("Cleared comparison history"))
        }
    }

    fun copyText(text: String, label: String = "MetaConfig") {
        copyToClipboard(text, "Copied $label")
    }

    fun shareText(text: String, title: String) {
        viewModelScope.launch {
            _uiEvents.emit(UiEvent.ShareText(text, title))
        }
    }

    fun shareFile(uri: android.net.Uri, mimeType: String, title: String) {
        viewModelScope.launch {
            _uiEvents.emit(UiEvent.ShareFile(uri, mimeType, title))
        }
    }

    fun showToast(message: String) {
        viewModelScope.launch {
            _uiEvents.emit(UiEvent.ShowToast(message))
        }
    }

    fun shareComparisonReport(report: ComparisonReport) {
        val summaryText = MappingCompareEngine.generateTextReport(report)
        viewModelScope.launch {
            _uiEvents.emit(UiEvent.ShareText(summaryText, "Share Comparison Report"))
        }
    }

    fun exportComparisonReportTxt(report: ComparisonReport) {
        val text = MappingCompareEngine.generateTextReport(report)
        viewModelScope.launch {
            _uiEvents.emit(UiEvent.ShareText(text, "Export Comparison Report (Text)"))
        }
    }

    fun exportComparisonReportJson(report: ComparisonReport) {
        val json = MappingCompareEngine.generateJsonReport(report)
        viewModelScope.launch {
            _uiEvents.emit(UiEvent.ShareText(json, "Export Comparison Report (JSON)"))
        }
    }

    fun buildExportContentForReport(
        report: ComparisonReport,
        type: ExportReportType,
        format: ExportFileFormat,
        categoryOverride: String? = null,
        selectedOnly: Boolean = false
    ): String {
        if (selectedOnly && _selectedResultKeys.value.isNotEmpty()) {
            val selectedItems = report.catalogFlags.filter { _selectedResultKeys.value.contains(it.name) }
            return MappingIntelligenceAnalyzer.generateCatalogListExport(
                title = "Selected Results (${selectedItems.size})",
                items = selectedItems,
                format = format
            )
        }
        return when (type) {
            ExportReportType.SINGLE_CATEGORY_EXPORT -> {
                val cat = categoryOverride ?: _catalogCategoryFilter.value
                MappingIntelligenceAnalyzer.generateSingleCategoryExport(report, cat, format)
            }
            ExportReportType.MULTI_FILE_MATRIX_REPORT -> {
                val multi = _multiFileReport.value
                if (multi != null) {
                    MappingIntelligenceAnalyzer.generateMultiFileExport(multi, format)
                } else {
                    MappingCompareEngine.generateExportContent(report, type, format)
                }
            }
            else -> MappingCompareEngine.generateExportContent(report, type, format)
        }
    }

    fun saveExportToUri(
        uri: Uri,
        report: ComparisonReport,
        type: ExportReportType,
        format: ExportFileFormat,
        categoryOverride: String? = null,
        selectedOnly: Boolean = false
    ) {
        viewModelScope.launch {
            try {
                val content = withContext(Dispatchers.Default) {
                    buildExportContentForReport(
                        report = report,
                        type = type,
                        format = format,
                        categoryOverride = categoryOverride,
                        selectedOnly = selectedOnly
                    )
                }
                withContext(Dispatchers.IO) {
                    StreamingJsonIo.writeTextToUriStreaming(
                        context = getApplication(),
                        uri = uri,
                        content = content,
                        toolId = "mapping_compare"
                    )
                }
                _uiEvents.emit(
                    UiEvent.ShowToast(
                        if (selectedOnly) "Exported ${_selectedResultKeys.value.size} selected items (${format.extension.uppercase()})"
                        else "Saved ${type.title} (${format.extension.uppercase()})"
                    )
                )
            } catch (e: Exception) {
                _uiEvents.emit(UiEvent.ShowToast("Save failed: ${e.message}"))
            }
        }
    }

    // ==========================================
    // Tool 1 Governance, 3-Way, Snapshots & Rules + Tool 2 Loader
    // ==========================================

    private fun loadGovernanceAndPreferences() {
        val app = getApplication<Application>()
        _mappingSnapshots.value = MappingGovernanceEngine.loadSnapshots(app)
        _customValidationRules.value = MappingGovernanceEngine.loadCustomRules(app)
        val savedPrefs = MappingGovernanceEngine.loadFilterPreferences(app)
        _catalogSortOption.value = savedPrefs.sortOption
        _catalogDisplayMode.value = savedPrefs.displayMode
        _catalogScopeFilter.value = savedPrefs.scopeFilter
        _compareQuickFilter.value = savedPrefs.quickFilter
        _namespaceFilter.value = savedPrefs.namespaceFilter
        _onlyInOneMappingFilter.value = savedPrefs.onlyInOneMapping
        _favoritesOnlyFilter.value = savedPrefs.favoritesOnly
        _selectedCatalogCategories.value = savedPrefs.selectedCategories
        _expandAllCatalogCategories.value = savedPrefs.expandAllCategories
        if (savedPrefs.selectedCategories.size == 1) {
            _catalogCategoryFilter.value = savedPrefs.selectedCategories.first()
        } else if (savedPrefs.selectedCategories.size > 1) {
            _catalogCategoryFilter.value = "${savedPrefs.selectedCategories.size} Categories"
        }
    }

    private fun persistCurrentFilterPreferences() {
        MappingGovernanceEngine.saveFilterPreferences(
            getApplication(),
            CompareFilterPreferences(
                sortOption = _catalogSortOption.value,
                displayMode = _catalogDisplayMode.value,
                scopeFilter = _catalogScopeFilter.value,
                quickFilter = _compareQuickFilter.value,
                namespaceFilter = _namespaceFilter.value,
                onlyInOneMapping = _onlyInOneMappingFilter.value,
                favoritesOnly = _favoritesOnlyFilter.value,
                selectedCategories = _selectedCatalogCategories.value,
                expandAllCategories = _expandAllCatalogCategories.value
            )
        )
    }

    fun resetCompareFilterPreferences() {
        _catalogSortOption.value = CatalogSortOption.ALPHABETICAL
        _catalogDisplayMode.value = CatalogDisplayMode.EXPANDED
        _catalogScopeFilter.value = CatalogScopeFilter.ALL
        _compareQuickFilter.value = CompareQuickFilter.ALL
        _namespaceFilter.value = "All"
        _onlyInOneMappingFilter.value = false
        _favoritesOnlyFilter.value = false
        _selectedCatalogCategories.value = emptySet()
        _catalogCategoryFilter.value = "See All Flags"
        _expandAllCatalogCategories.value = false
        persistCurrentFilterPreferences()
        viewModelScope.launch { _uiEvents.emit(UiEvent.ShowToast("Compare filter preferences reset")) }
    }

    fun saveCurrentCompareFilterPreferences() {
        persistCurrentFilterPreferences()
    }

    private fun rebuildGovernanceAsync(report: ComparisonReport) {
        viewModelScope.launch(Dispatchers.Default) {
            val rules = _customValidationRules.value
            val audit = MappingGovernanceEngine.buildGovernanceAudit(report, rules)
            _governanceAudit.value = audit
            val forecast = MappingGovernanceEngine.computeGrowthForecast(
                currentReport = report,
                snapshots = _mappingSnapshots.value,
                history = _compareHistory.value
            )
            _growthForecast.value = forecast
            refreshHistoricalActivityAsync()
        }
    }

    private fun refreshHistoricalActivityAsync() {
        viewModelScope.launch(Dispatchers.IO) {
            val historyItems = _compareHistory.value.take(10)
            val reports = historyItems.mapNotNull { rec ->
                repository.loadComparisonHistorySnapshot(rec.id)?.let { rep ->
                    "${rec.oldSourceName} → ${rec.newSourceName}" to rep
                }
            }
            val (freq, timeline) = MappingGovernanceEngine.analyzeHistoricalFlagActivity(
                historyReports = reports,
                targetFlagName = _activitySearchQuery.value.trim().takeIf { it.isNotEmpty() }
            )
            _frequentlyModifiedFlags.value = freq
            _flagActivityTimeline.value = timeline
        }
    }

    fun updateActivitySearchQuery(query: String) {
        _activitySearchQuery.value = query
        refreshHistoricalActivityAsync()
    }

    fun setThreeWaySource(slotIndex: Int, source: CompareSource) {
        when (slotIndex) {
            0 -> _threeWayBaseSource.value = source
            1 -> _threeWaySourceA.value = source
            2 -> _threeWaySourceB.value = source
        }
    }

    fun setThreeWaySourceFromUri(slotIndex: Int, uri: Uri, displayName: String) {
        setThreeWaySource(slotIndex, CompareSource.DeviceFile(uri, displayName))
    }

    fun setThreeWaySourceFromPaste(slotIndex: Int, rawJson: String, name: String) {
        setThreeWaySource(slotIndex, CompareSource.PastedJson(rawJson, name.ifBlank { "Pasted JSON" }))
    }

    fun runThreeWayComparison() {
        val base = _threeWayBaseSource.value
        val srcA = _threeWaySourceA.value
        val srcB = _threeWaySourceB.value
        if (srcA == null || srcB == null) {
            viewModelScope.launch { _uiEvents.emit(UiEvent.ShowToast("Select Branch A and Branch B for 3-Way comparison")) }
            return
        }
        viewModelScope.launch {
            _isComparing.value = true
            try {
                val baseFlags = repository.loadFlagsFromSource(base)
                val aFlags = repository.loadFlagsFromSource(srcA)
                val bFlags = repository.loadFlagsFromSource(srcB)
                val rep = withContext(Dispatchers.Default) {
                    MappingGovernanceEngine.compareThreeWay(
                        baseName = base.getLabel(),
                        baseFlags = baseFlags,
                        sourceAName = srcA.getLabel(),
                        sourceAFlags = aFlags,
                        sourceBName = srcB.getLabel(),
                        sourceBFlags = bFlags
                    )
                }
                _threeWayReport.value = rep
                // Also run standard diff Base vs B if no report is active
                if (_comparisonReport.value == null) {
                    val baseVsB = repository.compareMappings(base, srcB)
                    _comparisonReport.value = baseVsB
                    rebuildSearchIndexAsync(baseVsB)
                    rebuildGovernanceAsync(baseVsB)
                }
                _uiEvents.emit(UiEvent.ShowToast("3-Way compare complete: ${rep.conflictBetweenAAndB} conflicts, ${rep.addedInAOnly + rep.addedInBOnly} branch-only"))
            } catch (e: Exception) {
                _uiEvents.emit(UiEvent.ShowToast("3-Way compare failed: ${e.message}"))
            } finally {
                _isComparing.value = false
            }
        }
    }

    fun createMappingSnapshot(label: String) {
        val report = _comparisonReport.value ?: return
        val audit = _governanceAudit.value ?: MappingGovernanceEngine.buildGovernanceAudit(report, _customValidationRules.value)
        viewModelScope.launch(Dispatchers.IO) {
            val snap = MappingGovernanceEngine.createSnapshot(getApplication(), label, report, audit)
            _mappingSnapshots.value = MappingGovernanceEngine.loadSnapshots(getApplication())
            _growthForecast.value = MappingGovernanceEngine.computeGrowthForecast(report, _mappingSnapshots.value, _compareHistory.value)
            _uiEvents.emit(UiEvent.ShowToast("Saved snapshot '${snap.label}'"))
        }
    }

    fun restoreMappingSnapshot(snapshotId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val restored = MappingGovernanceEngine.restoreSnapshotReport(getApplication(), snapshotId)
            if (restored != null) {
                _comparisonReport.value = restored
                rebuildSearchIndexAsync(restored)
                rebuildGovernanceAsync(restored)
                _uiEvents.emit(UiEvent.ShowToast("Restored snapshot: ${restored.summary.newSourceName}"))
            } else {
                _uiEvents.emit(UiEvent.ShowToast("Snapshot file not found"))
            }
        }
    }

    fun deleteMappingSnapshot(snapshotId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _mappingSnapshots.value = MappingGovernanceEngine.deleteSnapshot(getApplication(), snapshotId)
            _comparisonReport.value?.let {
                _growthForecast.value = MappingGovernanceEngine.computeGrowthForecast(it, _mappingSnapshots.value, _compareHistory.value)
            }
            _uiEvents.emit(UiEvent.ShowToast("Snapshot deleted"))
        }
    }

    fun addCustomValidationRule(name: String, type: CustomRuleType, pattern: String, category: String) {
        val next = _customValidationRules.value + CustomValidationRule(
            name = name,
            type = type,
            patternOrValue = pattern,
            targetCategory = category
        )
        _customValidationRules.value = next
        MappingGovernanceEngine.saveCustomRules(getApplication(), next)
        _comparisonReport.value?.let { rebuildGovernanceAsync(it) }
    }

    fun toggleCustomValidationRule(ruleId: String) {
        val next = _customValidationRules.value.map {
            if (it.id == ruleId) it.copy(isEnabled = !it.isEnabled) else it
        }
        _customValidationRules.value = next
        MappingGovernanceEngine.saveCustomRules(getApplication(), next)
        _comparisonReport.value?.let { rebuildGovernanceAsync(it) }
    }

    fun deleteCustomValidationRule(ruleId: String) {
        val next = _customValidationRules.value.filterNot { it.id == ruleId }
        _customValidationRules.value = next
        MappingGovernanceEngine.saveCustomRules(getApplication(), next)
        _comparisonReport.value?.let { rebuildGovernanceAsync(it) }
    }

    fun runBulkCategoryValidation() {
        val report = _comparisonReport.value ?: return
        viewModelScope.launch(Dispatchers.Default) {
            val res = MappingGovernanceEngine.validateSelectedCategories(
                report = report,
                selectedCategories = _selectedCatalogCategories.value,
                customRules = _customValidationRules.value
            )
            _bulkCategoryValidation.value = res
            _uiEvents.emit(UiEvent.ShowToast("Validated ${res.size} categories"))
        }
    }

    fun toggleSubFlagSelection(subKey: String) {
        val next = _selectedSubFlagKeys.value.toMutableSet()
        if (!next.add(subKey)) next.remove(subKey)
        _selectedSubFlagKeys.value = next
    }

    fun buildSpecializedCompareExport(report: ComparisonReport, kind: String, format: ExportFileFormat): String {
        val cleanKind = kind.removePrefix("SHARE_")
        val audit = _governanceAudit.value ?: MappingGovernanceEngine.buildGovernanceAudit(report, _customValidationRules.value)
        return when (cleanKind) {
            "MULTI_CATEGORY" -> MappingGovernanceEngine.generateMultiCategoryExport(report, _selectedCatalogCategories.value, format)
            "SELECTED_UNIVERSAL" -> {
                val items = report.catalogFlags.filter { _selectedResultKeys.value.contains(it.name) }
                MappingGovernanceEngine.generateSelectedUniversalFlagsExport(items, format)
            }
            "SELECTED_SUBFLAGS" -> MappingGovernanceEngine.generateSelectedSubFlagsExport(report, _selectedSubFlagKeys.value, format)
            "CATEGORY_COMPARE" -> {
                val cat = _catalogCategoryFilter.value.takeIf { it != "See All Flags" && !it.endsWith("Categories") }
                    ?: report.categoryAnalytics.firstOrNull { it.totalUniqueFlags > 0 }?.categoryName
                    ?: "Reels"
                MappingGovernanceEngine.generateCategoryComparisonReport(report, cat, format)
            }
            else -> MappingGovernanceEngine.generateGovernanceAuditReport(report, audit, _growthForecast.value, format)
        }
    }

    fun saveRawTextToUri(uri: Uri, content: String, successToast: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                StreamingJsonIo.writeTextToUriStreaming(
                    context = getApplication(),
                    uri = uri,
                    content = content,
                    toolId = "mapping_compare"
                )
                _uiEvents.emit(UiEvent.ShowToast(successToast))
            } catch (e: Exception) {
                _uiEvents.emit(UiEvent.ShowToast("Save failed: ${e.message}"))
            }
        }
    }

    suspend fun getMappingIndexByType(useCustom: Boolean): MappingIndex {
        return MappingIndexService.getOrLoadIndex(getApplication(), useCustom)
    }

    suspend fun getActiveMappingIndex(): MappingIndex {
        return MappingIndexService.getOrLoadActiveIndex(getApplication())
    }

    suspend fun loadMappingFlagsByType(useCustom: Boolean): List<UniversalFlag> {
        return MappingIndexService.getOrLoadIndex(getApplication(), useCustom).flags
    }

    // ==========================================
    // Flag Analysis State & Management + Tool 4 Advanced Features
    // ==========================================

    private fun loadFlagAnalysisSavedData() {
        val app = getApplication<Application>()
        _savedAnalysisCollections.value = FlagAnalysisAdvancedEngine.loadCollections(app)
        _hasSavedAnalysisSession.value = FlagAnalysisAdvancedEngine.hasSavedAnalysisSession(app)
    }

    private fun scheduleRefreshAnalysisMetrics(
        state: ParsedBackupState,
        history: List<FlagChangeHistoryEntry> = _analysisChangeHistory.value,
        immediate: Boolean = false
    ) {
        metricsRefreshJob?.cancel()
        metricsRefreshJob = viewModelScope.launch(Dispatchers.Default) {
            if (!immediate) delay(450L)
            ensureActive()
            val stats = FlagAnalysisAdvancedEngine.getCategoryDistributionStats(state.flags)
            _analysisCategoryStats.value = stats
            val integrity = FlagAnalysisAdvancedEngine.verifyBackupIntegrity(state, rawContent = "")
            _analysisIntegrityReport.value = integrity
            withContext(Dispatchers.IO) {
                ensureActive()
                FlagAnalysisAdvancedEngine.saveAnalysisSessionSnapshot(getApplication(), state, history)
            }
            _hasSavedAnalysisSession.value = true
        }
    }

    fun toggleAnalysisCategoryExpanded(categoryName: String) {
        val next = _expandedAnalysisCategories.value.toMutableSet()
        if (next.contains(categoryName)) {
            next.remove(categoryName)
        } else {
            next.add(categoryName)
            val limits = _analysisCategoryDisplayLimits.value
            if (!limits.containsKey(categoryName)) {
                _analysisCategoryDisplayLimits.value = limits + (categoryName to 50)
            }
        }
        _expandedAnalysisCategories.value = next
    }

    fun loadMoreAnalysisCategoryFlags(categoryName: String, step: Int = 50) {
        val limits = _analysisCategoryDisplayLimits.value.toMutableMap()
        limits[categoryName] = (limits[categoryName] ?: 50) + step
        _analysisCategoryDisplayLimits.value = limits
    }

    fun restoreSavedFlagAnalysisSession() {
        viewModelScope.launch {
            val idx = MappingIndexService.getOrLoadActiveIndex(getApplication())
            val loaded = withContext(Dispatchers.IO) {
                FlagAnalysisAdvancedEngine.loadSavedAnalysisSession(getApplication(), idx.flags)
            }
            if (loaded != null) {
                val (restoredState, restoredRaw, restoredHistory) = loaded
                rawLoadedBackupContent = restoredRaw.takeIf { it.length <= 262_144 } ?: ""
                _flagAnalysisState.value = restoredState
                _analysisChangeHistory.value = restoredHistory
                _selectedAnalysisSubFlags.value = emptySet()
                _expandedAnalysisCategories.value = emptySet()
                _analysisCategoryDisplayLimits.value = emptyMap()
                _flagAnalysisSearchQuery.value = ""
                _flagAnalysisFilter.value = FlagAnalysisFilter.ALL
                _originalStateFilter.value = OriginalStateFilter.ANY
                _modifiedStateFilter.value = ModifiedStateFilter.ANY
                val slot = LoadedBackupSlot(
                    state = restoredState,
                    rawContent = "",
                    checksum = restoredState.fileChecksumSha256.ifEmpty { MetaToolsSharedUtils.shortChecksum(restoredRaw) },
                    detectedSchemaLabel = FlagAnalysisAdvancedEngine.identifyBackupType(restoredState)
                )
                if (_loadedBackupSlots.value.none { it.checksum == slot.checksum }) {
                    _loadedBackupSlots.value = (listOf(slot) + _loadedBackupSlots.value).take(5)
                }
                _activeBackupSlotId.value = _loadedBackupSlots.value.firstOrNull { it.checksum == slot.checksum }?.id
                scheduleRefreshAnalysisMetrics(restoredState, restoredHistory, immediate = true)
                _uiEvents.emit(UiEvent.ShowToast("Restored previous session (${restoredState.fileName})"))
            } else {
                _hasSavedAnalysisSession.value = false
                _uiEvents.emit(UiEvent.ShowToast("No saved session available"))
            }
        }
    }

    fun dismissSavedFlagAnalysisSession() {
        FlagAnalysisAdvancedEngine.clearSavedAnalysisSession(getApplication())
        _hasSavedAnalysisSession.value = false
    }

    fun importBackupFromUriForAnalysis(uri: Uri, fallbackName: String = "imported_backup.json") {
        analysisImportJob?.cancel(CancellationException("Replaced by new backup import"))
        val jobId = PerformanceDiagnosticsManager.startJob(
            toolId = "flag_analysis",
            title = "Analyze $fallbackName",
            stage = ProcessingStage.READING_FILE
        )
        analysisImportJob = viewModelScope.launch {
            _isAnalyzingBackup.value = true
            _operationProgress.value = OperationProgressState(
                isActive = true,
                stage = ProcessingStage.READING_FILE,
                toolId = "flag_analysis",
                detail = "Opening $fallbackName...",
                jobId = jobId
            )
            try {
                val app = getApplication<Application>()
                val desc = withContext(Dispatchers.IO) {
                    StreamingJsonIo.querySafFileDescriptor(app, uri, fallbackName)
                }
                _operationProgress.value = _operationProgress.value?.copy(
                    stage = ProcessingStage.BUILDING_INDEX,
                    detail = "Loading shared MetaConfig index..."
                )
                val mappingIdx = MappingIndexService.getOrLoadActiveIndex(app)
                PerformanceDiagnosticsManager.updateJobStage(jobId, ProcessingStage.RESOLVING_NAMES)
                _operationProgress.value = _operationProgress.value?.copy(
                    stage = ProcessingStage.RESOLVING_NAMES,
                    detail = "Streaming JSON & resolving names..."
                )

                val result = withContext(Dispatchers.IO) {
                    ensureActive()
                    app.contentResolver.openInputStream(uri)?.use { input ->
                        FlagAnalysisEngine.parseBackupStream(
                            inputStream = input,
                            fileName = desc.displayName,
                            mappingFlags = mappingIdx.flags,
                            mappingIndex = mappingIdx,
                            knownByteSize = desc.byteSize
                        )
                    } ?: Result.failure(IllegalStateException("Could not open selected file from storage."))
                }
                applyParsedAnalysisResult(result, desc.displayName, "", jobId)
            } catch (ce: CancellationException) {
                PerformanceDiagnosticsManager.finishJob(jobId, success = false, cancelled = true)
                _operationProgress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.CANCELLED,
                    toolId = "flag_analysis",
                    detail = "Analysis cancelled",
                    isCancelled = true
                )
            } catch (e: Exception) {
                PerformanceDiagnosticsManager.recordFailure("flag_analysis", ProcessingStage.PARSING_JSON, e)
                PerformanceDiagnosticsManager.finishJob(jobId, success = false)
                _operationProgress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.FAILED,
                    toolId = "flag_analysis",
                    detail = "Error loading backup",
                    errorMessage = e.message
                )
                _uiEvents.emit(UiEvent.ShowToast("Error loading backup: ${e.message}"))
            } finally {
                _isAnalyzingBackup.value = false
            }
        }
        analysisImportJob?.let { PerformanceDiagnosticsManager.attachJobHandle(jobId, it) }
    }

    fun loadBackupForAnalysis(content: String, fileName: String) {
        analysisImportJob?.cancel(CancellationException("Replaced by new backup import"))
        val jobId = PerformanceDiagnosticsManager.startJob(
            toolId = "flag_analysis",
            title = "Analyze $fileName",
            stage = ProcessingStage.PARSING_JSON
        )
        analysisImportJob = viewModelScope.launch {
            _isAnalyzingBackup.value = true
            _operationProgress.value = OperationProgressState(
                isActive = true,
                stage = ProcessingStage.PARSING_JSON,
                toolId = "flag_analysis",
                detail = "Parsing $fileName...",
                jobId = jobId
            )
            try {
                val mappingIdx = MappingIndexService.getOrLoadActiveIndex(getApplication())
                val result = withContext(Dispatchers.Default) {
                    ensureActive()
                    FlagAnalysisEngine.parseBackup(content, fileName, mappingIdx.flags, mappingIdx)
                }
                applyParsedAnalysisResult(result, fileName, content, jobId)
            } catch (ce: CancellationException) {
                PerformanceDiagnosticsManager.finishJob(jobId, success = false, cancelled = true)
                _operationProgress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.CANCELLED,
                    toolId = "flag_analysis",
                    detail = "Analysis cancelled",
                    isCancelled = true
                )
            } catch (e: Exception) {
                PerformanceDiagnosticsManager.recordFailure("flag_analysis", ProcessingStage.PARSING_JSON, e)
                PerformanceDiagnosticsManager.finishJob(jobId, success = false)
                _operationProgress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.FAILED,
                    toolId = "flag_analysis",
                    detail = "Error loading backup",
                    errorMessage = e.message
                )
                _uiEvents.emit(UiEvent.ShowToast("Error loading backup: ${e.message}"))
            } finally {
                _isAnalyzingBackup.value = false
            }
        }
        analysisImportJob?.let { PerformanceDiagnosticsManager.attachJobHandle(jobId, it) }
    }

    private suspend fun applyParsedAnalysisResult(
        result: Result<ParsedBackupState>,
        fileName: String,
        rawTextIfSmall: String,
        jobId: String
    ) {
        if (result.isSuccess) {
            val state = result.getOrThrow()
            PerformanceDiagnosticsManager.updateJobStage(jobId, ProcessingStage.ANALYZING_ENTRIES, state.totalUniversalFlags, state.totalUniversalFlags)
            rawLoadedBackupContent = rawTextIfSmall.takeIf { it.length <= 262_144 } ?: ""
            _flagAnalysisState.value = state
            _flagAnalysisSearchQuery.value = ""
            _flagAnalysisFilter.value = FlagAnalysisFilter.ALL
            _originalStateFilter.value = OriginalStateFilter.ANY
            _modifiedStateFilter.value = ModifiedStateFilter.ANY
            _selectedAnalysisSubFlags.value = emptySet()
            _expandedAnalysisCategories.value = emptySet()
            _analysisCategoryDisplayLimits.value = emptyMap()
            _analysisChangeHistory.value = emptyList()

            val checksum = state.fileChecksumSha256.ifEmpty {
                if (rawTextIfSmall.isNotEmpty()) MetaToolsSharedUtils.shortChecksum(rawTextIfSmall) else state.fileName
            }
            val existingSlot = _loadedBackupSlots.value.firstOrNull {
                it.state.fileName == fileName && it.checksum == checksum
            }
            val activeSlot = if (existingSlot != null) {
                existingSlot
            } else {
                val newSlot = LoadedBackupSlot(
                    state = state,
                    rawContent = "",
                    checksum = checksum,
                    detectedSchemaLabel = FlagAnalysisAdvancedEngine.identifyBackupType(state)
                )
                _loadedBackupSlots.value = (_loadedBackupSlots.value + newSlot).takeLast(5)
                newSlot
            }
            _activeBackupSlotId.value = activeSlot.id
            scheduleRefreshAnalysisMetrics(state, emptyList(), immediate = true)

            val app = getApplication<Application>()
            withContext(Dispatchers.IO) {
                MetaToolsSharedUtils.recordRecentFile(
                    app,
                    com.example.data.RecentFileEntry(
                        toolId = "flag_analysis",
                        fileName = fileName,
                        summary = "${state.totalUniversalFlags} flags • ${state.totalSubFlags} sub-flags"
                    )
                )
            }
            PerformanceDiagnosticsManager.recordFileMetrics(
                byteSize = state.byteSize,
                universalCount = state.totalUniversalFlags,
                subFlagCount = state.totalSubFlags
            )
            PerformanceDiagnosticsManager.finishJob(jobId, success = true)
            _operationProgress.value = OperationProgressState(
                isActive = false,
                stage = ProcessingStage.COMPLETED,
                toolId = "flag_analysis",
                detail = "Analyzed ${state.totalUniversalFlags} flags",
                progress = 1f,
                processedCount = state.totalUniversalFlags,
                totalCount = state.totalUniversalFlags
            )
            _uiEvents.emit(
                UiEvent.ShowToast(
                    "Loaded ${state.fileName}: ${state.totalUniversalFlags} flags, ${state.totalSubFlags} sub-flags"
                )
            )
        } else {
            val msg = result.exceptionOrNull()?.message ?: "Invalid backup"
            PerformanceDiagnosticsManager.finishJob(jobId, success = false)
            _operationProgress.value = OperationProgressState(
                isActive = false,
                stage = ProcessingStage.FAILED,
                toolId = "flag_analysis",
                detail = "Analysis failed",
                errorMessage = msg
            )
            _uiEvents.emit(UiEvent.ShowToast("Analysis failed: $msg"))
        }
    }

    fun exportAnalysisBackupToUri(
        uri: Uri,
        options: AnalysisExportOptions? = null,
        finalFileName: String? = null,
        onComplete: (Result<Unit>) -> Unit = {}
    ) {
        val currentState = _flagAnalysisState.value ?: return
        val usedOptions = options ?: FlagAnalysisEngine.defaultExportOptionsForState(currentState)
        val savedName = finalFileName?.takeIf { it.isNotBlank() }
            ?: FlagAnalysisEngine.getSuggestedExportFileName(currentState, usedOptions.format)
        analysisExportJob?.cancel(CancellationException("Replaced by newer export"))
        val jobId = PerformanceDiagnosticsManager.startJob(
            toolId = "flag_analysis",
            title = "Export $savedName",
            stage = ProcessingStage.GENERATING_OUTPUT
        )
        analysisExportJob = viewModelScope.launch {
            _operationProgress.value = OperationProgressState(
                isActive = true,
                stage = ProcessingStage.GENERATING_OUTPUT,
                toolId = "flag_analysis",
                detail = "Streaming ${usedOptions.format.displayName} export...",
                jobId = jobId
            )
            try {
                PerformanceDiagnosticsManager.updateJobStage(jobId, ProcessingStage.SAVING_FILE)
                withContext(Dispatchers.IO) {
                    StreamingJsonIo.writeToUriStreaming(
                        context = getApplication(),
                        uri = uri,
                        toolId = "flag_analysis"
                    ) { sink ->
                        FlagAnalysisEngine.writeExportToSink(
                            sink = sink,
                            state = currentState,
                            pretty = true,
                            options = usedOptions
                        )
                    }
                }
                PerformanceDiagnosticsManager.finishJob(jobId, success = true)
                _operationProgress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.COMPLETED,
                    toolId = "flag_analysis",
                    detail = "Saved $savedName (${usedOptions.format.displayName})",
                    progress = 1f
                )
                _uiEvents.emit(
                    UiEvent.ShowToast("Exported $savedName (${usedOptions.format.displayName}) successfully!")
                )
                onComplete(Result.success(Unit))
            } catch (ce: CancellationException) {
                PerformanceDiagnosticsManager.finishJob(jobId, success = false, cancelled = true)
                onComplete(Result.failure(ce))
            } catch (e: Exception) {
                PerformanceDiagnosticsManager.recordFailure("flag_analysis", ProcessingStage.SAVING_FILE, e)
                PerformanceDiagnosticsManager.finishJob(jobId, success = false)
                _operationProgress.value = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.FAILED,
                    toolId = "flag_analysis",
                    detail = "Export failed",
                    errorMessage = e.message
                )
                _uiEvents.emit(UiEvent.ShowToast("Export error: ${e.message}"))
                onComplete(Result.failure(e))
            }
        }
        analysisExportJob?.let { PerformanceDiagnosticsManager.attachJobHandle(jobId, it) }
    }

    fun toggleAnalysisSubFlag(universalCode: String, subCode: String) {
        val current = _flagAnalysisState.value ?: return
        val parentFlag = current.flags.firstOrNull { it.code == universalCode }
        val targetSub = parentFlag?.subFlags?.firstOrNull { it.subCode == subCode }
        val updatedFlags = FlagAnalysisEngine.toggleSubFlagState(current.flags, universalCode, subCode)
        val newHistory = if (parentFlag != null && targetSub != null) {
            listOf(
                FlagChangeHistoryEntry(
                    universalCode = universalCode,
                    universalName = parentFlag.name,
                    subCode = subCode,
                    subName = targetSub.name,
                    category = parentFlag.category,
                    previousState = targetSub.isEnabled,
                    newState = !targetSub.isEnabled,
                    actionSource = "Toggle"
                )
            ) + _analysisChangeHistory.value
        } else _analysisChangeHistory.value
        val updatedState = current.copy(flags = updatedFlags)
        _flagAnalysisState.value = updatedState
        _analysisChangeHistory.value = newHistory.take(300)
        scheduleRefreshAnalysisMetrics(updatedState, _analysisChangeHistory.value)
    }

    fun setAnalysisCategoryState(category: String, enable: Boolean) {
        val current = _flagAnalysisState.value ?: return
        viewModelScope.launch {
            val (updatedFlags, entries) = withContext(Dispatchers.Default) {
                val catKeys = FlagAnalysisAdvancedEngine.selectAllInCategory(current.flags, category)
                FlagAnalysisAdvancedEngine.applyBulkStateToSelectedSubFlags(
                    flags = current.flags,
                    selectedSubKeys = catKeys,
                    newEnabled = enable,
                    actionSource = "Category: $category"
                )
            }
            val newHistory = (entries + _analysisChangeHistory.value).take(300)
            val updatedState = current.copy(flags = updatedFlags)
            _flagAnalysisState.value = updatedState
            _analysisChangeHistory.value = newHistory
            scheduleRefreshAnalysisMetrics(updatedState, newHistory)
            _uiEvents.emit(
                UiEvent.ShowToast("${if (enable) "Enabled" else "Disabled"} all flags in $category")
            )
        }
    }

    fun setAnalysisAllFlagsState(enable: Boolean) {
        val current = _flagAnalysisState.value ?: return
        viewModelScope.launch {
            val (updatedFlags, entries) = withContext(Dispatchers.Default) {
                val allKeys = current.flags.flatMap { u -> u.subFlags.map { s -> "${u.code}::${s.subCode}" } }.toSet()
                FlagAnalysisAdvancedEngine.applyBulkStateToSelectedSubFlags(
                    flags = current.flags,
                    selectedSubKeys = allKeys,
                    newEnabled = enable,
                    actionSource = "Global ${if (enable) "Enable" else "Disable"}"
                )
            }
            val newHistory = (entries + _analysisChangeHistory.value).take(300)
            val updatedState = current.copy(flags = updatedFlags)
            _flagAnalysisState.value = updatedState
            _analysisChangeHistory.value = newHistory
            scheduleRefreshAnalysisMetrics(updatedState, newHistory)
            _uiEvents.emit(
                UiEvent.ShowToast("${if (enable) "Enabled" else "Disabled"} all flags in backup")
            )
        }
    }

    fun resetAnalysisSubFlag(universalCode: String, subCode: String) {
        val current = _flagAnalysisState.value ?: return
        val parentFlag = current.flags.firstOrNull { it.code == universalCode }
        val targetSub = parentFlag?.subFlags?.firstOrNull { it.subCode == subCode }
        val updatedFlags = FlagAnalysisEngine.resetSubFlagToOriginal(current.flags, universalCode, subCode)
        val newHistory = if (parentFlag != null && targetSub != null && targetSub.isEnabled != targetSub.originalEnabled) {
            listOf(
                FlagChangeHistoryEntry(
                    universalCode = universalCode,
                    universalName = parentFlag.name,
                    subCode = subCode,
                    subName = targetSub.name,
                    category = parentFlag.category,
                    previousState = targetSub.isEnabled,
                    newState = targetSub.originalEnabled,
                    actionSource = "Restore"
                )
            ) + _analysisChangeHistory.value
        } else _analysisChangeHistory.value
        val updatedState = current.copy(flags = updatedFlags)
        _flagAnalysisState.value = updatedState
        _analysisChangeHistory.value = newHistory.take(300)
        scheduleRefreshAnalysisMetrics(updatedState, _analysisChangeHistory.value)
    }

    fun resetAllAnalysisFlags() {
        val current = _flagAnalysisState.value ?: return
        viewModelScope.launch {
            val (updatedFlags, entries) = withContext(Dispatchers.Default) {
                val modKeys = current.flags.flatMap { u ->
                    u.subFlags.filter { it.isModified }.map { "${u.code}::${it.subCode}" }
                }.toSet()
                FlagAnalysisAdvancedEngine.applyBulkStateToSelectedSubFlags(
                    flags = current.flags,
                    selectedSubKeys = modKeys,
                    newEnabled = null,
                    actionSource = "Restore All"
                )
            }
            val newHistory = (entries + _analysisChangeHistory.value).take(300)
            val updatedState = current.copy(flags = updatedFlags)
            _flagAnalysisState.value = updatedState
            _analysisChangeHistory.value = newHistory
            scheduleRefreshAnalysisMetrics(updatedState, newHistory)
            _uiEvents.emit(UiEvent.ShowToast("Reset all modified flags to original state"))
        }
    }

    fun toggleSelectAnalysisSubFlag(key: String) {
        val next = _selectedAnalysisSubFlags.value.toMutableSet()
        if (!next.add(key)) next.remove(key)
        _selectedAnalysisSubFlags.value = next
    }

    fun selectAllInCategoryForAnalysis(category: String) {
        val current = _flagAnalysisState.value ?: return
        _selectedAnalysisSubFlags.value =
            _selectedAnalysisSubFlags.value + FlagAnalysisAdvancedEngine.selectAllInCategory(current.flags, category)
    }

    fun selectUniversalFlagForAnalysis(universalCode: String) {
        val current = _flagAnalysisState.value ?: return
        val flag = current.flags.firstOrNull { it.code == universalCode } ?: return
        val keys = FlagAnalysisAdvancedEngine.selectAllInUniversal(flag)
        val allAlreadySelected = keys.isNotEmpty() && keys.all { _selectedAnalysisSubFlags.value.contains(it) }
        _selectedAnalysisSubFlags.value = if (allAlreadySelected) {
            _selectedAnalysisSubFlags.value - keys
        } else {
            _selectedAnalysisSubFlags.value + keys
        }
    }

    fun invertAnalysisSelection() {
        val current = _flagAnalysisState.value ?: return
        viewModelScope.launch {
            val inverted = withContext(Dispatchers.Default) {
                FlagAnalysisAdvancedEngine.invertSelection(current.flags, _selectedAnalysisSubFlags.value)
            }
            _selectedAnalysisSubFlags.value = inverted
        }
    }

    fun clearAnalysisSelection() {
        _selectedAnalysisSubFlags.value = emptySet()
    }

    fun applyBulkStateToSelectedAnalysisSubFlags(enable: Boolean?) {
        val current = _flagAnalysisState.value ?: return
        val sel = _selectedAnalysisSubFlags.value
        if (sel.isEmpty()) return
        val actionLabel = when (enable) {
            true -> "Bulk Enable (${sel.size})"
            false -> "Bulk Disable (${sel.size})"
            null -> "Bulk Restore (${sel.size})"
        }
        viewModelScope.launch {
            val (updatedFlags, entries) = withContext(Dispatchers.Default) {
                FlagAnalysisAdvancedEngine.applyBulkStateToSelectedSubFlags(
                    flags = current.flags,
                    selectedSubKeys = sel,
                    newEnabled = enable,
                    actionSource = actionLabel
                )
            }
            val newHistory = (entries + _analysisChangeHistory.value).take(300)
            val updatedState = current.copy(flags = updatedFlags)
            _flagAnalysisState.value = updatedState
            _analysisChangeHistory.value = newHistory
            scheduleRefreshAnalysisMetrics(updatedState, newHistory)
            val verb = when (enable) {
                true -> "Enabled"
                false -> "Disabled"
                null -> "Restored"
            }
            _uiEvents.emit(UiEvent.ShowToast("$verb ${entries.size} selected subflags"))
        }
    }

    fun addBackupSlotFromUriForComparison(uri: Uri, fallbackName: String = "compare_backup.json") {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val desc = withContext(Dispatchers.IO) { StreamingJsonIo.querySafFileDescriptor(app, uri, fallbackName) }
            val idx = MappingIndexService.getOrLoadActiveIndex(app)
            val result = withContext(Dispatchers.IO) {
                app.contentResolver.openInputStream(uri)?.use { stream ->
                    FlagAnalysisEngine.parseBackupStream(
                        inputStream = stream,
                        fileName = desc.displayName,
                        mappingFlags = idx.flags,
                        mappingIndex = idx,
                        knownByteSize = desc.byteSize
                    )
                } ?: Result.failure(IllegalStateException("Could not open comparison file"))
            }
            if (result.isSuccess) {
                val parsed = result.getOrThrow()
                val slot = LoadedBackupSlot(
                    state = parsed,
                    rawContent = "",
                    checksum = parsed.fileChecksumSha256,
                    detectedSchemaLabel = FlagAnalysisAdvancedEngine.identifyBackupType(parsed)
                )
                _loadedBackupSlots.value = (_loadedBackupSlots.value + slot).takeLast(5)
                val current = _flagAnalysisState.value
                if (current != null) {
                    _multiBackupCompareReport.value = withContext(Dispatchers.Default) {
                        FlagAnalysisAdvancedEngine.compareBackups(
                            stateA = current,
                            stateB = slot.state,
                            useCurrentStateA = true,
                            useCurrentStateB = true,
                            labelA = "${current.fileName} (Active)",
                            labelB = slot.state.fileName
                        )
                    }
                }
                _uiEvents.emit(UiEvent.ShowToast("Added comparison slot: ${desc.displayName}"))
            } else {
                _uiEvents.emit(UiEvent.ShowToast("Invalid backup slot: ${result.exceptionOrNull()?.message}"))
            }
        }
    }

    fun addBackupSlotForComparison(content: String, fileName: String) {
        viewModelScope.launch {
            val idx = MappingIndexService.getOrLoadActiveIndex(getApplication())
            val result = withContext(Dispatchers.Default) {
                FlagAnalysisEngine.parseBackup(content, fileName, idx.flags, idx)
            }
            if (result.isSuccess) {
                val parsed = result.getOrThrow()
                val slot = LoadedBackupSlot(
                    state = parsed,
                    rawContent = "",
                    checksum = parsed.fileChecksumSha256.ifEmpty { MetaToolsSharedUtils.shortChecksum(content) },
                    detectedSchemaLabel = FlagAnalysisAdvancedEngine.identifyBackupType(parsed)
                )
                val updated = (_loadedBackupSlots.value + slot).takeLast(5)
                _loadedBackupSlots.value = updated
                val current = _flagAnalysisState.value
                if (current != null) {
                    _multiBackupCompareReport.value = withContext(Dispatchers.Default) {
                        FlagAnalysisAdvancedEngine.compareBackups(
                            stateA = current,
                            stateB = slot.state,
                            useCurrentStateA = true,
                            useCurrentStateB = true,
                            labelA = "${current.fileName} (Active)",
                            labelB = slot.state.fileName
                        )
                    }
                }
                _uiEvents.emit(UiEvent.ShowToast("Added comparison slot: $fileName"))
            } else {
                _uiEvents.emit(UiEvent.ShowToast("Invalid backup slot: ${result.exceptionOrNull()?.message}"))
            }
        }
    }

    fun switchActiveBackupSlot(slot: LoadedBackupSlot) {
        rawLoadedBackupContent = slot.rawContent
        _flagAnalysisState.value = slot.state
        _activeBackupSlotId.value = slot.id
        _selectedAnalysisSubFlags.value = emptySet()
        _expandedAnalysisCategories.value = emptySet()
        _analysisCategoryDisplayLimits.value = emptyMap()
        _analysisChangeHistory.value = emptyList()
        scheduleRefreshAnalysisMetrics(slot.state, emptyList(), immediate = true)
        viewModelScope.launch {
            _uiEvents.emit(UiEvent.ShowToast("Switched to slot: ${slot.state.fileName}"))
        }
    }

    fun compareBeforeAfterCurrentEdits() {
        val current = _flagAnalysisState.value ?: return
        viewModelScope.launch {
            _multiBackupCompareReport.value = withContext(Dispatchers.Default) {
                FlagAnalysisAdvancedEngine.compareBackups(
                    stateA = current,
                    stateB = current,
                    useCurrentStateA = false,
                    useCurrentStateB = true,
                    labelA = "${current.fileName} (Before Edits)",
                    labelB = "${current.fileName} (After Edits)"
                )
            }
        }
    }

    fun compareTwoLoadedSlots(slotA: LoadedBackupSlot, slotB: LoadedBackupSlot) {
        viewModelScope.launch {
            _multiBackupCompareReport.value = withContext(Dispatchers.Default) {
                FlagAnalysisAdvancedEngine.compareBackups(
                    stateA = slotA.state,
                    stateB = slotB.state,
                    useCurrentStateA = true,
                    useCurrentStateB = true,
                    labelA = slotA.state.fileName,
                    labelB = slotB.state.fileName
                )
            }
        }
    }

    fun removeBackupSlot(slotId: String) {
        _loadedBackupSlots.value = _loadedBackupSlots.value.filterNot { it.id == slotId }
    }

    fun saveAnalysisCollection(name: String, description: String) {
        val current = _flagAnalysisState.value ?: return
        val sel = _selectedAnalysisSubFlags.value
        if (sel.isEmpty()) return
        val col = FlagAnalysisAdvancedEngine.buildCollectionFromSelection(name, description, current.flags, sel)
        val updated = listOf(col) + _savedAnalysisCollections.value
        _savedAnalysisCollections.value = updated
        FlagAnalysisAdvancedEngine.saveCollections(getApplication(), updated)
        viewModelScope.launch { _uiEvents.emit(UiEvent.ShowToast("Saved collection '${col.name}' (${col.entries.size} items)")) }
    }

    fun applyAnalysisCollection(collection: SavedFlagCollection) {
        val current = _flagAnalysisState.value ?: return
        viewModelScope.launch {
            val (updatedFlags, entries) = withContext(Dispatchers.Default) {
                FlagAnalysisAdvancedEngine.applyCollectionToFlags(current.flags, collection)
            }
            val newHistory = (entries + _analysisChangeHistory.value).take(300)
            val updatedState = current.copy(flags = updatedFlags)
            _flagAnalysisState.value = updatedState
            _analysisChangeHistory.value = newHistory
            scheduleRefreshAnalysisMetrics(updatedState, newHistory)
            _uiEvents.emit(UiEvent.ShowToast("Applied '${collection.name}': ${entries.size} changes"))
        }
    }

    fun deleteAnalysisCollection(collectionId: String) {
        val updated = _savedAnalysisCollections.value.filterNot { it.id == collectionId }
        _savedAnalysisCollections.value = updated
        FlagAnalysisAdvancedEngine.saveCollections(getApplication(), updated)
    }

    fun compareSavedCollections(colA: SavedFlagCollection, colB: SavedFlagCollection) {
        _collectionComparisonResult.value = FlagAnalysisAdvancedEngine.compareTwoCollections(colA, colB)
    }

    fun importCollectionsFromJson(rawJson: String) {
        val imported = FlagAnalysisAdvancedEngine.parseCollectionsJson(rawJson)
        if (imported.isNotEmpty()) {
            val updated = (imported + _savedAnalysisCollections.value).distinctBy { it.id }
            _savedAnalysisCollections.value = updated
            FlagAnalysisAdvancedEngine.saveCollections(getApplication(), updated)
            viewModelScope.launch { _uiEvents.emit(UiEvent.ShowToast("Imported ${imported.size} flag collections")) }
        } else {
            viewModelScope.launch { _uiEvents.emit(UiEvent.ShowToast("No valid collections found in file")) }
        }
    }

    fun undoAnalysisChangeEntry(entry: FlagChangeHistoryEntry) {
        val current = _flagAnalysisState.value ?: return
        val updatedFlags = FlagAnalysisEngine.updateSubFlagState(
            flags = current.flags,
            universalCode = entry.universalCode,
            subCode = entry.subCode,
            newEnabled = entry.previousState
        )
        val remaining = _analysisChangeHistory.value.filterNot { it.id == entry.id }
        val updatedState = current.copy(flags = updatedFlags)
        _flagAnalysisState.value = updatedState
        _analysisChangeHistory.value = remaining
        scheduleRefreshAnalysisMetrics(updatedState, remaining)
    }

    fun clearAnalysisHistory() {
        _analysisChangeHistory.value = emptyList()
    }

    fun setFlagAnalysisSearchQuery(query: String) {
        _flagAnalysisSearchQuery.value = query
    }

    fun setFlagAnalysisSearchMode(mode: FlagAnalysisSearchMode) {
        _flagAnalysisSearchMode.value = mode
    }

    fun setFlagAnalysisSubFlagsOnly(enabled: Boolean) {
        _flagAnalysisSubFlagsOnly.value = enabled
    }

    fun setFlagAnalysisMappedOnly(enabled: Boolean) {
        _flagAnalysisMappedOnly.value = enabled
    }

    fun setFlagAnalysisSelectedOnly(enabled: Boolean) {
        _flagAnalysisSelectedOnly.value = enabled
    }

    fun commitFlagAnalysisSearchHistory(query: String = _flagAnalysisSearchQuery.value) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        val updated = (listOf(trimmed) + _flagAnalysisRecentSearches.value.filterNot { it == trimmed }).take(12)
        _flagAnalysisRecentSearches.value = updated
        prefs.edit().putString("fa_recent_searches", updated.joinToString("\n")).apply()
    }

    fun toggleFavoriteFlagAnalysisSearch(query: String = _flagAnalysisSearchQuery.value) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        val current = _flagAnalysisFavoriteSearches.value
        val updated = if (current.contains(trimmed)) current.filterNot { it == trimmed } else (listOf(trimmed) + current).take(12)
        _flagAnalysisFavoriteSearches.value = updated
        prefs.edit().putString("fa_fav_searches", updated.joinToString("\n")).apply()
    }

    fun clearFlagAnalysisRecentSearches() {
        _flagAnalysisRecentSearches.value = emptyList()
        prefs.edit().remove("fa_recent_searches").apply()
    }

    fun clearAllFlagAnalysisFilters() {
        _flagAnalysisSearchQuery.value = ""
        _flagAnalysisFilter.value = FlagAnalysisFilter.ALL
        _originalStateFilter.value = OriginalStateFilter.ANY
        _modifiedStateFilter.value = ModifiedStateFilter.ANY
        _flagAnalysisSearchMode.value = FlagAnalysisSearchMode.PARTIAL
        _flagAnalysisSubFlagsOnly.value = false
        _flagAnalysisMappedOnly.value = false
        _flagAnalysisSelectedOnly.value = false
    }

    fun editAnalysisSubFlagValue(universalCode: String, subCode: String, newRawValue: String) {
        val current = _flagAnalysisState.value ?: return
        val parentFlag = current.flags.firstOrNull { it.code == universalCode }
        val targetSub = parentFlag?.subFlags?.firstOrNull { it.subCode == subCode }
        val updatedFlags = FlagAnalysisSearchEngine.updateSubFlagValue(current.flags, universalCode, subCode, newRawValue)
        val newHistory = if (parentFlag != null && targetSub != null) {
            listOf(
                FlagChangeHistoryEntry(
                    universalCode = universalCode,
                    universalName = parentFlag.name,
                    subCode = subCode,
                    subName = targetSub.name,
                    category = parentFlag.category,
                    previousState = targetSub.isEnabled,
                    newState = newRawValue.trim().equals("true", ignoreCase = true),
                    actionSource = "Value Edit ($newRawValue)"
                )
            ) + _analysisChangeHistory.value
        } else _analysisChangeHistory.value
        val updatedState = current.copy(flags = updatedFlags)
        _flagAnalysisState.value = updatedState
        _analysisChangeHistory.value = newHistory.take(300)
        scheduleRefreshAnalysisMetrics(updatedState, _analysisChangeHistory.value)
        viewModelScope.launch { _uiEvents.emit(UiEvent.ShowToast("Updated ${targetSub?.name ?: subCode}")) }
    }

    fun setFlagAnalysisFilter(filter: FlagAnalysisFilter) {
        _flagAnalysisFilter.value = filter
    }

    fun setOriginalStateFilter(filter: OriginalStateFilter) {
        _originalStateFilter.value = filter
    }

    fun setModifiedStateFilter(filter: ModifiedStateFilter) {
        _modifiedStateFilter.value = filter
    }

    fun clearFlagAnalysis() {
        analysisImportJob?.cancel(CancellationException("Cleared analysis"))
        metricsRefreshJob?.cancel()
        _flagAnalysisState.value = null
        _flagAnalysisComputed.value = FlagAnalysisUiComputedState()
        _flagAnalysisSearchQuery.value = ""
        _flagAnalysisFilter.value = FlagAnalysisFilter.ALL
        _originalStateFilter.value = OriginalStateFilter.ANY
        _modifiedStateFilter.value = ModifiedStateFilter.ANY
        _flagAnalysisSearchMode.value = FlagAnalysisSearchMode.PARTIAL
        _flagAnalysisSubFlagsOnly.value = false
        _flagAnalysisMappedOnly.value = false
        _flagAnalysisSelectedOnly.value = false
        _selectedAnalysisSubFlags.value = emptySet()
        _expandedAnalysisCategories.value = emptySet()
        _analysisCategoryDisplayLimits.value = emptyMap()
        _analysisChangeHistory.value = emptyList()
        _analysisIntegrityReport.value = null
        _analysisCategoryStats.value = emptyList()
        _multiBackupCompareReport.value = null
        _collectionComparisonResult.value = null
        _activeBackupSlotId.value = null
    }

    // =========================================================================
    // Smart Changelog, Comparison Filter Presets, Analytics & Version History
    // =========================================================================

    private fun loadChangelogAndVersionHistoryState() {
        val app = getApplication<Application>()
        _changelogApplication.value = MappingChangelogStorage.loadLastApplicationName(app)
        val templates = MappingChangelogStorage.loadTemplates(app)
        _availableChangelogTemplates.value = templates
        val activeId = MappingChangelogStorage.loadActiveTemplateId(app)
        _activeChangelogTemplate.value = templates.firstOrNull { it.id == activeId } ?: templates.first()
        _savedChangelogs.value = MappingChangelogStorage.loadSavedChangelogs(app)
        _savedFilterPresets.value = MappingChangelogStorage.loadFilterPresets(app)
        _mappingVersionHistory.value = MappingVersionHistoryEngine.loadVersionEntries(app)
        _recentChangelogVersions.value = MappingChangelogStorage.loadRecentVersions(app)
        _exportCenterHistory.value = MappingChangelogStorage.loadExportCenterHistory(app)
        _flagAnalysisRecentSearches.value = prefs.getString("fa_recent_searches", "")
            ?.split('\n')?.filter { it.isNotBlank() }.orEmpty()
        _flagAnalysisFavoriteSearches.value = prefs.getString("fa_fav_searches", "")
            ?.split('\n')?.filter { it.isNotBlank() }.orEmpty()
    }

    private fun refreshChangelogAndAnalyticsAsync(report: ComparisonReport, resetUndo: Boolean) {
        viewModelScope.launch(Dispatchers.Default) {
            val metrics = MappingChangelogEngine.computeAnalyticsMetrics(report)
            _analyticsMetrics.value = metrics
            val doc = MappingChangelogEngine.generateChangelog(
                report = report,
                application = _changelogApplication.value,
                version = _changelogVersion.value,
                template = _activeChangelogTemplate.value
            )
            val txt = MappingChangelogEngine.formatAsTxt(doc, _activeChangelogTemplate.value)
            val cards = MappingChangelogExportCenterEngine.buildAllCards(
                report = report,
                application = _changelogApplication.value,
                version = _changelogVersion.value,
                optionsByType = _exportCenterOptions.value,
                ambiguousResolutions = _ambiguousResolutions.value,
                overriddenSplitReliableKeys = _overriddenSplitReliableKeys.value
            )
            if (resetUndo) {
                changelogUndoStack.clear()
                changelogRedoStack.clear()
                _canUndoChangelog.value = false
                _canRedoChangelog.value = false
            }
            _currentChangelogDoc.value = doc
            _changelogRawText.value = txt
            _exportCenterCards.value = cards
        }
    }

    private fun rebuildExportCenterCardsOnly() {
        val report = _comparisonReport.value ?: return
        viewModelScope.launch(Dispatchers.Default) {
            _exportCenterCards.value = MappingChangelogExportCenterEngine.buildAllCards(
                report = report,
                application = _changelogApplication.value,
                version = _changelogVersion.value,
                optionsByType = _exportCenterOptions.value,
                ambiguousResolutions = _ambiguousResolutions.value,
                overriddenSplitReliableKeys = _overriddenSplitReliableKeys.value
            )
        }
    }

    private fun pushChangelogUndoSnapshot(description: String) {
        val current = _currentChangelogDoc.value ?: return
        if (changelogUndoStack.size >= 30) changelogUndoStack.removeFirst()
        changelogUndoStack.addLast(ChangelogEditorSnapshot(current, description))
        changelogRedoStack.clear()
        _canUndoChangelog.value = changelogUndoStack.isNotEmpty()
        _canRedoChangelog.value = false
    }

    fun setChangelogApplication(applicationName: String) {
        _changelogApplication.value = applicationName
        MappingChangelogStorage.saveLastApplicationName(getApplication(), applicationName)
        rebuildExportCenterCardsOnly()
        val doc = _currentChangelogDoc.value ?: return
        val updated = doc.copy(
            application = applicationName.ifBlank { "Instagram" },
            rawTextOverride = null,
            isManuallyEdited = false
        )
        _currentChangelogDoc.value = updated
        _changelogRawText.value = MappingChangelogEngine.formatAsTxt(updated, _activeChangelogTemplate.value)
    }

    fun setChangelogVersion(version: String) {
        _changelogVersion.value = version
        rebuildExportCenterCardsOnly()
        val doc = _currentChangelogDoc.value ?: return
        val updated = doc.copy(
            version = version.trim(),
            rawTextOverride = null,
            isManuallyEdited = false
        )
        _currentChangelogDoc.value = updated
        _changelogRawText.value = MappingChangelogEngine.formatAsTxt(updated, _activeChangelogTemplate.value)
    }

    fun selectChangelogTemplate(templateId: String) {
        val tpl = _availableChangelogTemplates.value.firstOrNull { it.id == templateId } ?: return
        _activeChangelogTemplate.value = tpl
        MappingChangelogStorage.saveActiveTemplateId(getApplication(), tpl.id)
        val report = _comparisonReport.value ?: return
        val doc = MappingChangelogEngine.generateChangelog(
            report = report,
            application = _changelogApplication.value,
            version = _changelogVersion.value,
            template = tpl
        )
        _currentChangelogDoc.value = doc
        _changelogRawText.value = MappingChangelogEngine.formatAsTxt(doc, tpl)
    }

    fun saveOrUpdateChangelogTemplate(template: ChangelogTemplateConfig) {
        val current = _availableChangelogTemplates.value
        val updatedList = if (current.any { it.id == template.id && !it.isBuiltIn }) {
            current.map { if (it.id == template.id) template.copy(isBuiltIn = false) else it }
        } else {
            val copyAsCustom = if (template.isBuiltIn) {
                template.copy(
                    id = "tpl_${System.currentTimeMillis()}",
                    name = "${template.name} (Custom)",
                    isBuiltIn = false
                )
            } else template
            current + copyAsCustom
        }
        val savedTpl = updatedList.lastOrNull { it.name == template.name } ?: template
        _availableChangelogTemplates.value = updatedList
        _activeChangelogTemplate.value = savedTpl
        MappingChangelogStorage.saveCustomTemplates(getApplication(), updatedList)
        MappingChangelogStorage.saveActiveTemplateId(getApplication(), savedTpl.id)
        _comparisonReport.value?.let { refreshChangelogAndAnalyticsAsync(it, resetUndo = false) }
        viewModelScope.launch { _uiEvents.emit(UiEvent.ShowToast("Saved template '${savedTpl.name}'")) }
    }

    fun deleteChangelogTemplate(templateId: String) {
        val target = _availableChangelogTemplates.value.firstOrNull { it.id == templateId } ?: return
        if (target.isBuiltIn) return
        val updated = _availableChangelogTemplates.value.filterNot { it.id == templateId }
        _availableChangelogTemplates.value = updated
        MappingChangelogStorage.saveCustomTemplates(getApplication(), updated)
        if (_activeChangelogTemplate.value.id == templateId) {
            selectChangelogTemplate("tpl_default")
        }
    }

    fun restoreDefaultChangelogTemplates() {
        val builtIn = MappingChangelogEngine.builtInTemplates()
        _availableChangelogTemplates.value = builtIn
        MappingChangelogStorage.saveCustomTemplates(getApplication(), builtIn)
        selectChangelogTemplate("tpl_default")
        viewModelScope.launch { _uiEvents.emit(UiEvent.ShowToast("Restored default changelog templates")) }
    }

    fun editChangelogRawText(newText: String) {
        val current = _currentChangelogDoc.value ?: return
        if (newText == _changelogRawText.value) return
        pushChangelogUndoSnapshot("Edit changelog text")
        val updated = current.copy(rawTextOverride = newText, isManuallyEdited = true)
        _currentChangelogDoc.value = updated
        _changelogRawText.value = newText
    }

    fun updateChangelogCustomSection(title: String, body: String) {
        val current = _currentChangelogDoc.value ?: return
        pushChangelogUndoSnapshot("Update custom section")
        val updated = current.copy(
            customSectionTitle = title,
            customSectionBody = body,
            rawTextOverride = null,
            isManuallyEdited = true
        )
        _currentChangelogDoc.value = updated
        _changelogRawText.value = MappingChangelogEngine.formatAsTxt(updated, _activeChangelogTemplate.value)
    }

    fun undoChangelogEdit() {
        val snap = changelogUndoStack.removeLastOrNull() ?: return
        val current = _currentChangelogDoc.value
        if (current != null) {
            changelogRedoStack.addLast(ChangelogEditorSnapshot(current, snap.description))
        }
        _currentChangelogDoc.value = snap.document
        _changelogRawText.value = MappingChangelogEngine.formatAsTxt(snap.document, _activeChangelogTemplate.value)
        _canUndoChangelog.value = changelogUndoStack.isNotEmpty()
        _canRedoChangelog.value = changelogRedoStack.isNotEmpty()
    }

    fun redoChangelogEdit() {
        val snap = changelogRedoStack.removeLastOrNull() ?: return
        val current = _currentChangelogDoc.value
        if (current != null) {
            changelogUndoStack.addLast(ChangelogEditorSnapshot(current, snap.description))
        }
        _currentChangelogDoc.value = snap.document
        _changelogRawText.value = MappingChangelogEngine.formatAsTxt(snap.document, _activeChangelogTemplate.value)
        _canUndoChangelog.value = changelogUndoStack.isNotEmpty()
        _canRedoChangelog.value = changelogRedoStack.isNotEmpty()
    }

    fun regenerateChangelog() {
        val report = _comparisonReport.value ?: return
        pushChangelogUndoSnapshot("Regenerate auto changelog")
        val regenerated = MappingChangelogEngine.generateChangelog(
            report = report,
            application = _changelogApplication.value,
            version = _changelogVersion.value,
            template = _activeChangelogTemplate.value
        )
        _currentChangelogDoc.value = regenerated
        _changelogRawText.value = MappingChangelogEngine.formatAsTxt(regenerated, _activeChangelogTemplate.value)
        viewModelScope.launch { _uiEvents.emit(UiEvent.ShowToast("Restored auto-generated changelog")) }
    }

    fun copyChangelogComplete() {
        val txt = _changelogRawText.value
        if (txt.isNotBlank()) copyToClipboard(txt, "Copied complete changelog")
    }

    fun copyChangelogSection(section: ChangelogSectionType) {
        val doc = _currentChangelogDoc.value ?: return
        val txt = MappingChangelogEngine.formatSectionAsTxt(doc, section, _activeChangelogTemplate.value)
        copyToClipboard(txt, "Copied ${section.title}")
    }

    fun shareChangelogAsText() {
        val txt = _changelogRawText.value
        if (txt.isBlank()) return
        val doc = _currentChangelogDoc.value
        val title = buildString {
            append(doc?.application ?: "Instagram")
            if (!doc?.version.isNullOrBlank()) append(" ${doc?.version}")
            append(" Changelog")
        }
        viewModelScope.launch { _uiEvents.emit(UiEvent.ShareText(txt, title)) }
    }

    fun shareChangelogAsFile(format: ChangelogExportFormat) {
        val doc = _currentChangelogDoc.value ?: return
        viewModelScope.launch {
            val content = buildChangelogExportContent(format)
            val fileName = MappingChangelogEngine.suggestedFileName(doc.application, doc.version, format.extension)
            val uri = withContext(Dispatchers.IO) {
                MappingChangelogEngine.writeShareTempFile(getApplication(), fileName, content)
            }
            _uiEvents.emit(UiEvent.ShareFile(uri, format.mimeType, "Share $fileName"))
        }
    }

    fun buildChangelogExportContent(format: ChangelogExportFormat): String {
        val doc = _currentChangelogDoc.value ?: return ""
        val tpl = _activeChangelogTemplate.value
        return when (format) {
            ChangelogExportFormat.TXT -> MappingChangelogEngine.formatAsTxt(doc, tpl)
            ChangelogExportFormat.JSON -> MappingChangelogEngine.formatAsJson(doc, tpl)
            ChangelogExportFormat.HTML -> MappingChangelogEngine.formatAsHtml(doc, tpl)
            ChangelogExportFormat.PDF -> MappingChangelogEngine.formatAsTxt(doc, tpl)
        }
    }

    fun saveCurrentChangelogToLibrary(customTitle: String) {
        val doc = _currentChangelogDoc.value ?: return
        val report = _comparisonReport.value
        val tpl = _activeChangelogTemplate.value
        val txt = MappingChangelogEngine.formatAsTxt(doc, tpl)
        val json = MappingChangelogEngine.formatAsJson(doc, tpl)
        val html = MappingChangelogEngine.formatAsHtml(doc, tpl)
        val resolvedTitle = customTitle.trim().ifBlank {
            buildString {
                append(doc.application)
                if (doc.version.isNotBlank()) append(" ${doc.version}")
                append(" Changelog")
            }
        }
        val rev = SavedChangelogRevision(
            revisionNumber = 1,
            savedAt = System.currentTimeMillis(),
            application = doc.application,
            version = doc.version,
            txtContent = txt,
            note = if (doc.isManuallyEdited) "Manual edit" else "Auto-generated"
        )
        val rec = SavedChangelogRecord(
            title = resolvedTitle,
            application = doc.application,
            version = doc.version,
            oldSourceName = report?.summary?.oldSourceName ?: "",
            newSourceName = report?.summary?.newSourceName ?: "",
            txtContent = txt,
            jsonContent = json,
            htmlContent = html,
            templateId = tpl.id,
            summary = doc.summary,
            revisions = listOf(rev)
        )
        val updated = listOf(rec) + _savedChangelogs.value
        _savedChangelogs.value = updated
        MappingChangelogStorage.saveSavedChangelogs(getApplication(), updated)
        viewModelScope.launch { _uiEvents.emit(UiEvent.ShowToast("Saved changelog '$resolvedTitle'")) }
    }

    fun loadSavedChangelog(record: SavedChangelogRecord) {
        _changelogApplication.value = record.application
        _changelogVersion.value = record.version
        val currentDoc = _currentChangelogDoc.value ?: ChangelogDocument(
            application = record.application,
            version = record.version,
            summary = record.summary
        )
        val updated = currentDoc.copy(
            application = record.application,
            version = record.version,
            summary = record.summary,
            rawTextOverride = record.txtContent,
            isManuallyEdited = true
        )
        _currentChangelogDoc.value = updated
        _changelogRawText.value = record.txtContent
        viewModelScope.launch { _uiEvents.emit(UiEvent.ShowToast("Loaded '${record.title}'")) }
    }

    fun renameSavedChangelog(id: String, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        val updated = _savedChangelogs.value.map {
            if (it.id == id) it.copy(title = clean, updatedAt = System.currentTimeMillis()) else it
        }
        _savedChangelogs.value = updated
        MappingChangelogStorage.saveSavedChangelogs(getApplication(), updated)
    }

    fun duplicateSavedChangelog(id: String) {
        val target = _savedChangelogs.value.firstOrNull { it.id == id } ?: return
        val copy = target.copy(
            id = "chg_${java.util.UUID.randomUUID().toString().take(8)}",
            title = "${target.title} (Copy)",
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            isPinned = false
        )
        val updated = listOf(copy) + _savedChangelogs.value
        _savedChangelogs.value = updated
        MappingChangelogStorage.saveSavedChangelogs(getApplication(), updated)
    }

    fun toggleSavedChangelogFavorite(id: String) {
        val updated = _savedChangelogs.value.map {
            if (it.id == id) it.copy(isFavorite = !it.isFavorite) else it
        }
        _savedChangelogs.value = updated
        MappingChangelogStorage.saveSavedChangelogs(getApplication(), updated)
    }

    fun toggleSavedChangelogPin(id: String) {
        val updated = _savedChangelogs.value.map {
            if (it.id == id) it.copy(isPinned = !it.isPinned) else it
        }.sortedWith(compareByDescending<SavedChangelogRecord> { it.isPinned }.thenByDescending { it.updatedAt })
        _savedChangelogs.value = updated
        MappingChangelogStorage.saveSavedChangelogs(getApplication(), updated)
    }

    fun deleteSavedChangelog(id: String) {
        val updated = _savedChangelogs.value.filterNot { it.id == id }
        _savedChangelogs.value = updated
        MappingChangelogStorage.saveSavedChangelogs(getApplication(), updated)
    }

    fun compareTwoSavedChangelogs(left: SavedChangelogRecord, right: SavedChangelogRecord) {
        _changelogCompareResult.value = MappingChangelogEngine.compareSavedChangelogs(left, right)
    }

    fun clearChangelogCompareResult() {
        _changelogCompareResult.value = null
    }

    // Comparison Filters & Presets
    fun updateComparisonFilterConfig(config: ComparisonFilterConfig) {
        _comparisonFilterConfig.value = config
        val raw = unfilteredComparisonReport ?: return
        viewModelScope.launch {
            val filtered = withContext(Dispatchers.Default) {
                MappingChangelogEngine.applyComparisonFilters(raw, config)
            }
            _comparisonReport.value = filtered
            rebuildSearchIndexAsync(filtered)
            refreshChangelogAndAnalyticsAsync(filtered, resetUndo = false)
        }
    }

    fun resetComparisonFilters() {
        updateComparisonFilterConfig(ComparisonFilterConfig())
    }

    fun saveComparisonFilterPreset(name: String) {
        val clean = name.trim().ifEmpty { "Preset ${_savedFilterPresets.value.size + 1}" }
        val preset = _comparisonFilterConfig.value.copy(
            id = "flt_${System.currentTimeMillis()}",
            name = clean
        )
        val updated = listOf(preset) + _savedFilterPresets.value
        _savedFilterPresets.value = updated
        MappingChangelogStorage.saveFilterPresets(getApplication(), updated)
        viewModelScope.launch { _uiEvents.emit(UiEvent.ShowToast("Saved filter preset '$clean'")) }
    }

    fun applyComparisonFilterPreset(preset: ComparisonFilterConfig) {
        updateComparisonFilterConfig(preset)
        viewModelScope.launch { _uiEvents.emit(UiEvent.ShowToast("Applied preset '${preset.name}'")) }
    }

    fun deleteComparisonFilterPreset(id: String) {
        val updated = _savedFilterPresets.value.filterNot { it.id == id }
        _savedFilterPresets.value = updated
        MappingChangelogStorage.saveFilterPresets(getApplication(), updated)
    }

    fun revalidateCurrentComparison() {
        runComparison()
    }

    fun buildValidationReportText(): String {
        val rep = _comparisonReport.value ?: return ""
        return MappingChangelogEngine.buildValidationReportText(rep)
    }

    fun sendComparisonToBackupUpdater() {
        val rep = unfilteredComparisonReport ?: _comparisonReport.value
        if (rep == null) {
            viewModelScope.launch { _uiEvents.emit(UiEvent.ShowToast("Run a comparison first")) }
            return
        }
        viewModelScope.launch {
            val oldFlags = rep.oldDiagnostics?.validFlags?.takeIf { it.isNotEmpty() }
                ?: runCatching { repository.loadFlagsFromSource(_oldCompareSource.value) }.getOrDefault(emptyList())
            val newFlags = rep.newDiagnostics?.validFlags?.takeIf { it.isNotEmpty() }
                ?: _newCompareSource.value?.let { runCatching { repository.loadFlagsFromSource(it) }.getOrNull() }
                ?: emptyList()
            if (oldFlags.isEmpty() || newFlags.isEmpty()) {
                _uiEvents.emit(UiEvent.ShowToast("Both Old and New mappings are required for Backup Updater"))
                return@launch
            }
            MappingCompareHandoff.setPending(
                MappingCompareHandoffPayload(
                    oldSourceName = rep.summary.oldSourceName,
                    oldFlags = oldFlags,
                    newSourceName = rep.summary.newSourceName,
                    newFlags = newFlags
                )
            )
            _activeToolTab.value = ActiveToolTab.MAPPING_COMPARATOR_BACKUP_UPDATER
        }
    }

    // Mapping Version History & Flag Timeline
    fun saveCurrentMappingVersion(isNewSide: Boolean, customLabel: String, userVersion: String?) {
        val rep = unfilteredComparisonReport ?: _comparisonReport.value
        viewModelScope.launch {
            val flags = withContext(Dispatchers.IO) {
                if (isNewSide) {
                    rep?.newDiagnostics?.validFlags?.takeIf { it.isNotEmpty() }
                        ?: _newCompareSource.value?.let { repository.loadFlagsFromSource(it) }
                        ?: emptyList()
                } else {
                    rep?.oldDiagnostics?.validFlags?.takeIf { it.isNotEmpty() }
                        ?: repository.loadFlagsFromSource(_oldCompareSource.value)
                }
            }
            if (flags.isEmpty()) {
                _uiEvents.emit(UiEvent.ShowToast("No flags loaded on selected side"))
                return@launch
            }
            val srcName = if (isNewSide) {
                rep?.summary?.newSourceName ?: _newCompareSource.value?.getLabel() ?: "New Mapping"
            } else {
                rep?.summary?.oldSourceName ?: _oldCompareSource.value.getLabel()
            }
            val byteSize = if (isNewSide) rep?.summary?.newByteSize ?: 0L else rep?.summary?.oldByteSize ?: 0L
            val health = if (isNewSide) rep?.summary?.newHealthScore ?: 100 else rep?.summary?.oldHealthScore ?: 100
            val saved = withContext(Dispatchers.IO) {
                MappingVersionHistoryEngine.saveMappingVersion(
                    context = getApplication(),
                    flags = flags,
                    sourceName = srcName,
                    customLabel = customLabel,
                    userVersion = userVersion,
                    byteSize = byteSize,
                    healthScore = health
                )
            }
            _mappingVersionHistory.value = MappingVersionHistoryEngine.loadVersionEntries(getApplication())
            _uiEvents.emit(UiEvent.ShowToast("Saved version '${saved.label}' (${saved.universalCount} flags)"))
        }
    }

    fun renameMappingVersion(id: String, newLabel: String, newUserVersion: String?) {
        _mappingVersionHistory.value = MappingVersionHistoryEngine.renameVersion(
            context = getApplication(),
            versionId = id,
            newLabel = newLabel,
            newUserVersion = newUserVersion
        )
    }

    fun deleteMappingVersion(id: String) {
        _mappingVersionHistory.value = MappingVersionHistoryEngine.deleteVersion(getApplication(), id)
        if (_flagTimelineQuery.value.isNotBlank()) lookupFlagTimeline(_flagTimelineQuery.value)
    }

    fun compareTwoMappingVersions(older: SavedMappingVersionEntry, newer: SavedMappingVersionEntry) {
        viewModelScope.launch {
            _isComparing.value = true
            try {
                val rep = withContext(Dispatchers.Default) {
                    MappingVersionHistoryEngine.compareSavedVersions(getApplication(), older, newer)
                }
                if (rep == null) {
                    _uiEvents.emit(UiEvent.ShowToast("Unable to load saved version files"))
                    return@launch
                }
                unfilteredComparisonReport = rep
                val filtered = withContext(Dispatchers.Default) {
                    MappingChangelogEngine.applyComparisonFilters(rep, _comparisonFilterConfig.value)
                }
                _comparisonReport.value = filtered
                rebuildSearchIndexAsync(filtered)
                rebuildGovernanceAsync(filtered)
                refreshChangelogAndAnalyticsAsync(filtered, resetUndo = true)
                _uiEvents.emit(UiEvent.ShowToast("Compared '${older.label}' -> '${newer.label}'"))
            } finally {
                _isComparing.value = false
            }
        }
    }

    fun restoreMappingVersionIntoCompare(entry: SavedMappingVersionEntry, asOld: Boolean) {
        viewModelScope.launch {
            val file = java.io.File(java.io.File(getApplication<Application>().filesDir, "mapping_versions"), "${entry.id}.json")
            if (!file.exists()) {
                _uiEvents.emit(UiEvent.ShowToast("Version snapshot file not found"))
                return@launch
            }
            val uri = Uri.fromFile(file)
            val src = CompareSource.DeviceFile(uri, entry.label)
            if (asOld) setOldCompareSource(src) else setNewCompareSource(src)
            _uiEvents.emit(UiEvent.ShowToast("Restored '${entry.label}' to ${if (asOld) "Old" else "New"} Mapping"))
        }
    }

    fun lookupFlagTimeline(query: String) {
        _flagTimelineQuery.value = query
        if (query.trim().isEmpty()) {
            _flagTimelineResult.value = null
            return
        }
        viewModelScope.launch(Dispatchers.Default) {
            _flagTimelineResult.value = MappingVersionHistoryEngine.computeFlagLifecycle(getApplication(), query)
        }
    }

    fun buildMappingHistoryExportText(asJson: Boolean): String {
        return MappingVersionHistoryEngine.exportHistoryReport(
            entries = _mappingVersionHistory.value,
            lifecycle = _flagTimelineResult.value,
            asJson = asJson
        )
    }

    // =========================================================================
    // Changelog Export Center Actions (4 Independent Export Cards)
    // =========================================================================

    private fun mutateExportCenterOptions(
        type: ChangelogExportType,
        transform: (ExportCenterCardOptions) -> ExportCenterCardOptions
    ) {
        val currentMap = _exportCenterOptions.value
        val cur = currentMap[type] ?: ExportCenterCardOptions()
        _exportCenterOptions.value = currentMap + (type to transform(cur))
        rebuildExportCenterCardsOnly()
    }

    fun updateExportCenterSearch(type: ChangelogExportType, query: String) {
        mutateExportCenterOptions(type) { it.copy(searchQuery = query) }
    }

    fun toggleExportCenterCategory(type: ChangelogExportType, category: String) {
        mutateExportCenterOptions(type) { opt ->
            val next = if (opt.selectedCategories.contains(category)) {
                opt.selectedCategories - category
            } else {
                opt.selectedCategories + category
            }
            opt.copy(selectedCategories = next)
        }
    }

    fun clearExportCenterCategories(type: ChangelogExportType) {
        mutateExportCenterOptions(type) { it.copy(selectedCategories = emptySet()) }
    }

    fun setExportCenterSort(type: ChangelogExportType, sortMode: ExportCenterSortMode) {
        mutateExportCenterOptions(type) { it.copy(sortMode = sortMode) }
    }

    fun setExportCenterIncludeMetadata(type: ChangelogExportType, include: Boolean) {
        mutateExportCenterOptions(type) { it.copy(includeMetadata = include) }
    }

    fun setExportCenterIncludeTimestamp(type: ChangelogExportType, include: Boolean) {
        mutateExportCenterOptions(type) { it.copy(includeTimestamp = include) }
    }

    fun toggleExportCenterEntrySelection(type: ChangelogExportType, entryKey: String) {
        mutateExportCenterOptions(type) { opt ->
            val next = if (opt.selectedEntryKeys.contains(entryKey)) {
                opt.selectedEntryKeys - entryKey
            } else {
                opt.selectedEntryKeys + entryKey
            }
            opt.copy(selectedEntryKeys = next)
        }
    }

    fun selectAllExportCenterEntries(type: ChangelogExportType) {
        val card = _exportCenterCards.value[type] ?: return
        val allFilteredKeys = card.filteredEntries.mapTo(HashSet()) { it.entryKey }
        mutateExportCenterOptions(type) { it.copy(selectedEntryKeys = it.selectedEntryKeys + allFilteredKeys) }
    }

    fun deselectAllExportCenterEntries(type: ChangelogExportType) {
        mutateExportCenterOptions(type) { it.copy(selectedEntryKeys = emptySet()) }
    }

    fun editExportCenterText(type: ChangelogExportType, newText: String) {
        mutateExportCenterOptions(type) { it.copy(customTextOverride = newText) }
    }

    fun resetExportCenterText(type: ChangelogExportType) {
        mutateExportCenterOptions(type) { it.copy(customTextOverride = null) }
        viewModelScope.launch { _uiEvents.emit(UiEvent.ShowToast("Restored original generated text")) }
    }

    fun commitChangelogVersionPreset(version: String) {
        val clean = version.trim()
        if (clean.isEmpty()) return
        _changelogVersion.value = clean
        _recentChangelogVersions.value = MappingChangelogStorage.recordRecentVersion(getApplication(), clean)
        rebuildExportCenterCardsOnly()
        viewModelScope.launch { _uiEvents.emit(UiEvent.ShowToast("Saved version preset '$clean'")) }
    }

    fun resolveAmbiguousMatch(resolutionKey: String, action: AmbiguousResolutionAction) {
        _ambiguousResolutions.value = _ambiguousResolutions.value + (resolutionKey to action)
        rebuildExportCenterCardsOnly()
    }

    fun toggleSplitReliableRename(relKey: String) {
        val current = _overriddenSplitReliableKeys.value
        _overriddenSplitReliableKeys.value = if (current.contains(relKey)) current - relKey else current + relKey
        rebuildExportCenterCardsOnly()
    }

    fun copyExportCenterCard(type: ChangelogExportType, selectedOnly: Boolean) {
        val card = _exportCenterCards.value[type] ?: return
        if (selectedOnly && card.options.selectedEntryKeys.isEmpty()) {
            viewModelScope.launch { _uiEvents.emit(UiEvent.ShowToast("Select at least one entry first")) }
            return
        }
        val content = MappingChangelogExportCenterEngine.formatCard(card, ChangelogExportFormat.TXT, selectedOnly)
        when (val res = SafeClipboardHelper.copyToClipboard(getApplication(), type.title, content)) {
            is ClipboardWriteResult.Success -> {
                val msg = if (selectedOnly) "Copied selected ${type.title}" else "Copied ${type.title}"
                viewModelScope.launch { _uiEvents.emit(UiEvent.ShowToast(msg)) }
            }
            is ClipboardWriteResult.TooLarge -> {
                viewModelScope.launch { _uiEvents.emit(UiEvent.ShowToast(res.message)) }
            }
            is ClipboardWriteResult.Error -> {
                viewModelScope.launch { _uiEvents.emit(UiEvent.ShowToast(res.message)) }
            }
        }
    }

    fun buildExportCenterContent(
        type: ChangelogExportType,
        format: ChangelogExportFormat,
        selectedOnly: Boolean
    ): String {
        val card = _exportCenterCards.value[type] ?: return ""
        if (selectedOnly && card.options.selectedEntryKeys.isEmpty()) return ""
        return MappingChangelogExportCenterEngine.formatCard(card, format, selectedOnly)
    }

    fun suggestedExportCenterFileName(
        type: ChangelogExportType,
        format: ChangelogExportFormat,
        selectedOnly: Boolean
    ): String {
        return MappingChangelogExportCenterEngine.suggestedFileName(
            type = type,
            application = _changelogApplication.value,
            version = _changelogVersion.value,
            format = format,
            selectedOnly = selectedOnly
        )
    }

    fun shareExportCenterCardText(type: ChangelogExportType, selectedOnly: Boolean) {
        val content = buildExportCenterContent(type, ChangelogExportFormat.TXT, selectedOnly)
        if (content.isBlank()) {
            viewModelScope.launch { _uiEvents.emit(UiEvent.ShowToast("Nothing selected to share")) }
            return
        }
        viewModelScope.launch { _uiEvents.emit(UiEvent.ShareText(content, type.title)) }
    }

    fun shareExportCenterCardFile(type: ChangelogExportType, format: ChangelogExportFormat, selectedOnly: Boolean) {
        val card = _exportCenterCards.value[type] ?: return
        if (selectedOnly && card.options.selectedEntryKeys.isEmpty()) {
            viewModelScope.launch { _uiEvents.emit(UiEvent.ShowToast("Select entries before exporting selected")) }
            return
        }
        viewModelScope.launch {
            val content = MappingChangelogExportCenterEngine.formatCard(card, format, selectedOnly)
            val fileName = suggestedExportCenterFileName(type, format, selectedOnly)
            val uri = withContext(Dispatchers.IO) {
                MappingChangelogEngine.writeShareTempFile(getApplication(), fileName, content)
            }
            _uiEvents.emit(UiEvent.ShareFile(uri, format.mimeType, "Share $fileName"))
        }
    }

    fun saveExportCenterCardToHistory(type: ChangelogExportType, customTitle: String = "") {
        val card = _exportCenterCards.value[type] ?: return
        val txt = MappingChangelogExportCenterEngine.formatCard(card, ChangelogExportFormat.TXT, selectedOnly = false)
        val json = MappingChangelogExportCenterEngine.formatCard(card, ChangelogExportFormat.JSON, selectedOnly = false)
        val html = MappingChangelogExportCenterEngine.formatCard(card, ChangelogExportFormat.HTML, selectedOnly = false)
        val title = customTitle.trim().ifBlank {
            buildString {
                append(card.application)
                if (card.version.isNotBlank()) append(" ${card.version}")
                append(" - ${type.shortLabel}")
            }
        }
        if (card.version.isNotBlank()) {
            _recentChangelogVersions.value = MappingChangelogStorage.recordRecentVersion(getApplication(), card.version)
        }
        val record = ExportCenterHistoryRecord(
            exportType = type,
            title = title,
            application = card.application,
            version = card.version,
            entryCount = card.filteredCount,
            categoryCount = card.categoryCount,
            txtContent = txt,
            jsonContent = json,
            htmlContent = html
        )
        val updated = listOf(record) + _exportCenterHistory.value
        _exportCenterHistory.value = updated
        MappingChangelogStorage.saveExportCenterHistory(getApplication(), updated)
        viewModelScope.launch { _uiEvents.emit(UiEvent.ShowToast("Saved '${record.title}' to Export History")) }
    }

    fun reopenExportCenterHistoryRecord(record: ExportCenterHistoryRecord) {
        _changelogApplication.value = record.application
        _changelogVersion.value = record.version
        mutateExportCenterOptions(record.exportType) { it.copy(customTextOverride = record.txtContent) }
        viewModelScope.launch { _uiEvents.emit(UiEvent.ShowToast("Reopened '${record.title}'")) }
    }

    fun deleteExportCenterHistoryRecord(id: String) {
        val updated = _exportCenterHistory.value.filterNot { it.id == id }
        _exportCenterHistory.value = updated
        MappingChangelogStorage.saveExportCenterHistory(getApplication(), updated)
    }

    fun compareExportCenterHistoryRecords(left: ExportCenterHistoryRecord, right: ExportCenterHistoryRecord) {
        _exportCenterCompareResult.value = MappingChangelogExportCenterEngine.compareHistoryRecords(left, right)
    }

    fun clearExportCenterCompareResult() {
        _exportCenterCompareResult.value = null
    }

    private data class SearchFilterOptionsTuple(
        val searchMode: FlagAnalysisSearchMode,
        val subFlagsOnly: Boolean,
        val mappedOnly: Boolean,
        val selectedOnly: Boolean,
        val selectedSubKeys: Set<String>
    )

    private data class AnalysisPipelineInputs(
        val state: ParsedBackupState?,
        val query: String,
        val activeFilter: FlagAnalysisFilter,
        val origFilter: OriginalStateFilter,
        val modFilter: ModifiedStateFilter,
        val opts: SearchFilterOptionsTuple
    )
}
