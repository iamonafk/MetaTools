package com.example.data.registry

import com.example.model.FeatureModuleId
import com.example.model.FeatureRecord
import com.example.model.FeatureStatus

/**
 * Audited, non-duplicative feature inventory for Core Modules (1–9).
 * Every TESTED / IMPLEMENTED record maps directly to real existing MetaTools source files.
 */
internal fun buildCoreModuleRecords(): List<FeatureRecord> = buildList {
    fun addItem(
        id: String,
        name: String,
        module: FeatureModuleId,
        category: String,
        description: String,
        status: FeatureStatus,
        deps: String,
        tests: String = if (status == FeatureStatus.TESTED) "Existing Suite" else "Pending",
        perms: String = "None",
        phase: Int = 3,
        errorHandling: String = "Validates inputs and surfaces actionable status without crashing"
    ) {
        add(
            FeatureRecord(
                id = id,
                name = name,
                module = module,
                category = category,
                description = description,
                status = status,
                requiredPermissions = perms,
                dependencies = deps,
                compatibility = "Android 8.0+ • Offline",
                errorHandling = errorHandling,
                testCoverage = tests,
                phase = phase
            )
        )
    }

    // 1. Flags Tab & Universal Flag Explorer (Target: 500)
    val fl = FeatureModuleId.FLAGS_EXPLORER
    addItem("FLG-001", "66-Category Flag Hierarchy", fl, "Explorer", "Browse Universal Flags organized across MetaConfig categories using active mapping source.", FeatureStatus.TESTED, "MetaConfigParser / FlagsScreen", "MetaConfigParserTest")
    addItem("FLG-002", "Universal Flag Name Search", fl, "Search", "Case-insensitive multi-token search across Universal Flag names and categories.", FeatureStatus.TESTED, "FlagSearchMatcher", "FlagsTabStudioComprehensiveTest")
    addItem("FLG-003", "Stable ID Numeric Lookup", fl, "Search", "Resolve Universal Flags by exact or partial numeric Stable ID codes.", FeatureStatus.TESTED, "FlagSearchMatcher", "FlagsTabStudioComprehensiveTest")
    addItem("FLG-004", "SubFlag Code & Name Filtering", fl, "Search", "Search nested SubFlags by identifier code or human-readable name inside parent flags.", FeatureStatus.TESTED, "FlagsStudioSearchAndFilterEngine", "FlagsTabStudioComprehensiveTest")
    addItem("FLG-005", "Universal Flag Explorer Tool", fl, "Explorer", "Dedicated sortable explorer with SubFlag count sorting and copyable IDs.", FeatureStatus.TESTED, "MetaConfigAndBackupToolsUi", "AdvancedToolsTest")
    addItem("FLG-006", "Flag Dependency Structural Analysis", fl, "Relationships", "Detects real duplicate codes, shared prefix clusters, large parent hubs, and unmapped backup keys.", FeatureStatus.TESTED, "MetaConfigAndBackupToolsEngine", "AdvancedToolsTest")
    addItem("FLG-007", "SubFlag Value Inspector & Editor", fl, "Editing", "Inspect and edit individual SubFlag values inside a Universal Flag sheet.", FeatureStatus.TESTED, "FlagsSubFlagEditorDialog", "FlagsTabStudioComprehensiveTest")
    addItem("FLG-008", "Bulk Flag Selection & Operations", fl, "Bulk Actions", "Select multiple Universal Flags or SubFlags for batch toggle, copy, or export.", FeatureStatus.TESTED, "FlagsStudioController", "FlagsTabStudioComprehensiveTest")
    addItem("FLG-009", "Favorite & Pinned Flags", fl, "Collections", "Bookmark frequently inspected flags for quick filtering inside Flags Studio.", FeatureStatus.TESTED, "FlagsStudioStorage", "FlagsTabStudioComprehensiveTest")
    addItem("FLG-010", "Custom Flag Presets & Filter Sets", fl, "Collections", "Save and reapply named filter/selection presets across sessions.", FeatureStatus.TESTED, "FlagsPresetsBulkAndPrefsDialogs", "FlagsTabStudioComprehensiveTest")
    addItem("FLG-011", "MetaConfig Editor (Universal & SubFlags)", fl, "Editing", "Edit Universal Flags, Stable IDs, SubFlag IDs, values, and ordering with validation and preview.", FeatureStatus.TESTED, "MetaConfigAndBackupToolsEngine", "AdvancedToolsTest")
    addItem("FLG-012", "Flag Preset Manager", fl, "Collections", "Create, edit, duplicate, export, import, and restore reusable flag collections locally.", FeatureStatus.IMPLEMENTED, "AdvancedToolsStore / MetaConfigAndBackupToolsUi")
    addItem("FLG-013", "Flag Collection Manager", fl, "Collections", "Group research flags into named collections with SubFlag checklists and JSON export.", FeatureStatus.IMPLEMENTED, "InstagramResearchToolsUi / AdvancedToolsStore")
    addItem("FLG-014", "SubFlag Code Finder", fl, "Search", "Cross-flag instant lookup for SubFlag numeric IDs across the entire active mapping.", FeatureStatus.IMPLEMENTED, "MetaConfigAndBackupToolsEngine.filterSubFlagsByQuery")
    addItem("FLG-015", "Shared Mapping Index Cache", fl, "Performance", "Single in-memory parsed mapping index shared across Flags, Tools, and Research screens.", FeatureStatus.TESTED, "MappingIndexService", "PerformanceStressTest")
    addItem("FLG-016", "Safe Clipboard Copy Actions", fl, "Clipboard", "Copy flag names, codes, or SubFlag bundles safely with size limits.", FeatureStatus.TESTED, "SafeClipboardHelper", "FlagsTabStudioComprehensiveTest")
    addItem("FLG-017", "Saved Regex Search Profiles", fl, "Search", "Save named regex query filters with history pinning inside Flags Studio.", FeatureStatus.PLANNED, "FlagsStudioSearchAndFilterEngine", phase = 3)
    addItem("FLG-018", "Per-Flag Inline Edit Timeline", fl, "History", "Chronological change ledger showing every manual value edit per Universal Flag.", FeatureStatus.PLANNED, "FlagsStudioStorage", phase = 3)
    addItem("FLG-019", "Custom User Category Grouping", fl, "Organization", "Allow custom virtual categories layered on top of mapping categories without mutating source JSON.", FeatureStatus.PLANNED, "FlagsStudioStorage", phase = 3)
    addItem("FLG-020", "Live Server Rollout Sync", fl, "Restrictions", "Automatically pull live Instagram rollout states from private Meta servers.", FeatureStatus.UNSUPPORTED, "Private Meta backend (prohibited/unavailable)", phase = 1, errorHandling = "Explicitly unavailable; MetaTools operates on user-supplied mappings only")

    // 2. Mapping Comparator & Mapping Analyzer (Target: 350)
    val mc = FeatureModuleId.MAPPING_COMPARATOR
    addItem("CMP-001", "2-File Mapping Diff Engine", mc, "Comparison", "Compare baseline and target mappings to classify added, updated, removed, and unchanged entries.", FeatureStatus.TESTED, "MappingCompareEngine", "MappingCompareEngineTest")
    addItem("CMP-002", "3-Way Mapping Comparison", mc, "Comparison", "Compare Base, Branch A, and Branch B mappings to identify divergent flag changes.", FeatureStatus.TESTED, "MappingCompareEngine", "MappingToolAndFlagAnalysisUpgradeTest")
    addItem("CMP-003", "Multi-File Mapping Matrix", mc, "Comparison", "Compare 3+ mapping snapshots simultaneously across dynamic comparison slots.", FeatureStatus.TESTED, "MappingMultiFileSection", "MappingToolAndFlagAnalysisUpgradeTest")
    addItem("CMP-004", "Session Diff Comparison", mc, "History", "Compare two previously saved comparison history sessions.", FeatureStatus.TESTED, "MappingCompareEngine", "MappingToolAndFlagAnalysisUpgradeTest")
    addItem("CMP-005", "Structured Changelog Generator", mc, "Changelog", "Generates What's New (new Universal Flags only), Updated Flags (+/- SubFlags), and Removed sections.", FeatureStatus.TESTED, "MappingChangelogEngine", "ChangelogImprovementsTest")
    addItem("CMP-006", "Changelog Export Center (TXT/JSON/HTML/PDF)", mc, "Export", "Export full or selective changelogs with customizable design templates and PDF paging.", FeatureStatus.TESTED, "MappingChangelogExportCenterEngine / ChangelogPdfEngine", "ChangelogExportCenterAndGlobalFileManagerTest")
    addItem("CMP-007", "Duplicate & Conflict Detection", mc, "Integrity", "Detect duplicate Universal Flags, duplicate SubFlags, and conflicting identifiers.", FeatureStatus.TESTED, "MappingIntelligenceAnalyzer", "MappingCompareEngineTest")
    addItem("CMP-008", "Malformed & Incomplete Entry Diagnostics", mc, "Integrity", "Flag malformed mapping lines, missing names/codes, and broken parent-child relationships.", FeatureStatus.TESTED, "MappingDiagnosticsParser", "MappingCompareEngineTest")
    addItem("CMP-009", "Mapping Comparator & Backup Updater", mc, "Integration", "Compare active vs incoming mapping and safely integrate selected new entries into a backup.", FeatureStatus.TESTED, "MappingUpdaterCompareEngine / MappingUpdaterBackupEngine", "MappingComparatorBackupUpdaterTest")
    addItem("CMP-010", "Saved Changelog Library", mc, "History", "Save, rename, duplicate, and manage generated changelog documents locally.", FeatureStatus.TESTED, "MappingChangelogStorage", "ChangelogImprovementsTest")
    addItem("CMP-011", "Mapping Governance Snapshots", mc, "Integrity", "Capture health, integrity, and consistency snapshots with fingerprint hashes.", FeatureStatus.TESTED, "MappingGovernanceEngine", "MappingToolAndFlagAnalysisUpgradeTest")
    addItem("CMP-012", "Version History Timeline", mc, "History", "Track a specific flag across saved mapping versions over time.", FeatureStatus.TESTED, "MappingVersionHistoryEngine", "MappingToolAndFlagAnalysisUpgradeTest")
    addItem("CMP-013", "Flag Diff Viewer (Config A vs B)", mc, "Comparison", "Side-by-side diff for JSON and key=value flag configurations highlighting added/removed/modified.", FeatureStatus.TESTED, "MetaConfigAndBackupToolsEngine.diffFlagConfigs", "AdvancedToolsTest")
    addItem("CMP-014", "Selective Change Export Filtering", mc, "Export", "Export only user-checked diff rows or a single category slice.", FeatureStatus.TESTED, "MappingDetailAndExportDialogs", "MappingCompareEngineTest")
    addItem("CMP-015", "Automated Rename Similarity Scorer", mc, "Intelligence", "Fuzzy-score renamed Universal Flags whose numeric Stable IDs changed between versions.", FeatureStatus.PLANNED, "MappingIntelligenceAnalyzer", phase = 3)
    addItem("CMP-016", "Per-Change-Type Split ZIP Bundle", mc, "Export", "Export separate What's New, Updated, and Removed reports packaged in a single archive.", FeatureStatus.PLANNED, "MappingChangelogExportCenterEngine", phase = 3)

    // 3. Mapping Source & Mapping Merge (Target: 250)
    val ms = FeatureModuleId.MAPPING_SOURCE_MERGE
    addItem("MSM-001", "Built-in Askxtylishh.json Source", ms, "Sources", "Ships the default built-in MetaConfig mapping source with zero network requirement.", FeatureStatus.TESTED, "MetaConfigRepository", "MetaConfigParserTest")
    addItem("MSM-002", "Custom Mapping SAF Import & Validation", ms, "Sources", "Import external mapping JSON via SAF and validate structure before activating.", FeatureStatus.TESTED, "MetaConfigRepository / MetaConfigParser", "MetaConfigParserTest", perms = "SAF Read")
    addItem("MSM-003", "Source Switching Without Data Loss", ms, "Sources", "Switch between built-in and custom mappings while preserving user flags and backups.", FeatureStatus.TESTED, "MappingSourceDialog", "PartAMergeMappingAndBackupProvenanceTest")
    addItem("MSM-004", "Safe Additive Mapping Merge Engine", ms, "Merge", "Merges incoming mappings preserving existing records, preventing duplicates, and maintaining parent-child links.", FeatureStatus.TESTED, "MappingMergeEngine", "PartAMergeMappingAndBackupProvenanceTest")
    addItem("MSM-005", "Merge Preview & Conflict Resolution", ms, "Merge", "Preview additions, conflicts, and updates before committing any mapping merge.", FeatureStatus.TESTED, "MergeMappingDialog", "PartAMergeMappingAndBackupProvenanceTest")
    addItem("MSM-006", "Mapping Merge History & Backup", ms, "Recovery", "Retains recoverable pre-merge backups and merge summaries locally.", FeatureStatus.TESTED, "MappingMergeStorage", "PartAMergeMappingAndBackupProvenanceTest")
    addItem("MSM-007", "Multiple Named Custom Mapping Profiles", ms, "Sources", "Maintain a multi-profile library of custom mappings with quick alias switching and health badges.", FeatureStatus.PLANNED, "MetaConfigRepository", phase = 3)
    addItem("MSM-008", "Atomic Mapping Rollback Picker", ms, "Recovery", "Restore any historical pre-merge mapping snapshot with diff preview.", FeatureStatus.PLANNED, "MappingMergeStorage", phase = 3)

    // 4. Flag Analysis (Target: 300)
    val fa = FeatureModuleId.FLAG_ANALYSIS
    addItem("FAN-001", "iBackup & Standard JSON Import", fa, "Import", "Import iBackup or JSON files for flag decoding and inspection.", FeatureStatus.TESTED, "FlagAnalysisEngine", "FlagAnalysisEngineTest", perms = "SAF Read")
    addItem("FAN-002", "Numeric Code Resolution via Mapping DB", fa, "Analysis", "Resolve numeric flag and SubFlag codes against the active MetaConfig mapping.", FeatureStatus.TESTED, "FlagAnalysisEngine", "FlagAnalysisEngineTest")
    addItem("FAN-003", "Boolean & Non-Boolean Value Handling", fa, "Editing", "Inspect and edit boolean, integer, float, string, and structured flag values.", FeatureStatus.TESTED, "FlagAnalysisAdvancedEngine", "MappingToolAndFlagAnalysisUpgradeTest")
    addItem("FAN-004", "Unknown & Unmapped Code Detection", fa, "Integrity", "Highlight backup keys missing from the active mapping source without dropping them.", FeatureStatus.TESTED, "FlagAnalysisAdvancedEngine", "FlagAnalysisEngineTest")
    addItem("FAN-005", "Analysis Search & Multi-Facet Filter", fa, "Search", "Filter analyzed flags by category, resolution state, value type, and enabled status.", FeatureStatus.TESTED, "FlagAnalysisSearchEngine", "MappingToolAndFlagAnalysisUpgradeTest")
    addItem("FAN-006", "Bulk State Editing & Export", fa, "Bulk Actions", "Toggle analyzed flags in bulk and export modified backups preserving _qe_overrides_.", FeatureStatus.TESTED, "FlagAnalysisScreen", "FlagAnalysisEngineTest")
    addItem("FAN-007", "Streaming Large Backup Analysis", fa, "Performance", "Chunked streaming JSON parser avoids OOM on large backups.", FeatureStatus.TESTED, "StreamingJsonIo", "PerformanceStressTest")
    addItem("FAN-008", "Batch Multi-Backup Comparison Matrix", fa, "Batch", "Analyze and cross-tabulate multiple imported backup files in one session.", FeatureStatus.PLANNED, "FlagAnalysisAdvancedEngine", phase = 3)
    addItem("FAN-009", "Safe Malformed-JSON Auto-Recovery Wizard", fa, "Recovery", "Interactive repair suggestions for trailing commas, unescaped quotes, and truncated tails.", FeatureStatus.PLANNED, "FlagAnalysisEngine", phase = 3)

    // 5. Flag Information & Flag Parser (Target: 200)
    val fi = FeatureModuleId.FLAG_INFO_PARSER
    addItem("FIP-001", "Raw Flag Text Automatic Parser", fi, "Parsing", "Parse pasted raw flag metadata into structured editable cards.", FeatureStatus.TESTED, "FlagInformationParser", "FlagInformationParserTest")
    addItem("FIP-002", "Stable ID, Universe & Parameter Extraction", fi, "Extraction", "Extract Universal Flag name, Stable ID, Universe, parameters, and SubFlags.", FeatureStatus.TESTED, "FlagInformationParser", "FlagInformationParserTest")
    addItem("FIP-003", "Multi-Flag Batch Parsing", fi, "Parsing", "Separate multi-flag raw dumps into individual inspectable entries.", FeatureStatus.TESTED, "FlagInfoAdvancedEngine", "FlagInformationParserTest")
    addItem("FIP-004", "Individual Field Copy & Copy All", fi, "Clipboard", "Copy extracted fields individually or copy the complete structured block.", FeatureStatus.TESTED, "FlagInformationScreen", "FlagInformationParserTest")
    addItem("FIP-005", "Original Format Reconstruction", fi, "Export", "Rebuild clean original-format flag documentation text after edits.", FeatureStatus.TESTED, "FlagInfoAdvancedEngine", "FlagInformationParserTest")
    addItem("FIP-006", "Missing & Duplicate Parameter Validator", fi, "Validation", "Detect missing required fields and repeated parameter keys during parse.", FeatureStatus.TESTED, "FlagInfoAdvancedEngine", "FlagInformationParserTest")
    addItem("FIP-007", "Saved Parsing History & Records", fi, "History", "Persist parsed Flag Information records with search and quick reload.", FeatureStatus.PLANNED, "FlagInfoAdvancedEngine", phase = 3)

    // 6. Flag Transfer Manager (Target: 300)
    val ft = FeatureModuleId.FLAG_TRANSFER
    addItem("FTR-001", "Dual-File Browser (File A & B)", ft, "Workspace", "Inspect source and destination backups side-by-side with category trees.", FeatureStatus.TESTED, "FlagTransferViewModel", "FlagTransferEngineTest")
    addItem("FTR-002", "Selective Universal & SubFlag Transfer", ft, "Selection", "Select individual flags, SubFlags, or full categories with Select All / Deselect All.", FeatureStatus.TESTED, "FlagTransferEngine", "BackupFileMakerAndTransferTest")
    addItem("FTR-003", "Pre-Transfer Inline Editing", ft, "Editing", "Edit flag values, SubFlag codes, or names before applying transfers.", FeatureStatus.TESTED, "FlagTransferDialogs", "FlagTransferEngineTest")
    addItem("FTR-004", "Conflict Preview & Policy Resolution", ft, "Conflicts", "Explicitly preview collisions with skip, replace, merge, or manual review policies.", FeatureStatus.TESTED, "FlagTransferEngine", "FlagTransferEngineTest")
    addItem("FTR-005", "Draft Save & Transfer Export", ft, "Export", "Save transfer drafts locally and export safe merged outputs via SAF.", FeatureStatus.TESTED, "FlagTransferStorage", "FlagTransferEngineTest")
    addItem("FTR-006", "Multi-Source Batch Transfer Queue", ft, "Batch", "Queue transfers from 3+ source backups into a destination in one validated pass.", FeatureStatus.PLANNED, "FlagTransferViewModel", phase = 3)
    addItem("FTR-007", "Multi-Step Undo/Rollback Stack", ft, "Recovery", "Reverse individual transfer batches before final export.", FeatureStatus.PLANNED, "FlagTransferStorage", phase = 3)

    // 7. Backup File Maker (Target: 350)
    val bm = FeatureModuleId.BACKUP_MAKER
    addItem("BKM-001", "Create Backup From Scratch or Mapping", bm, "Creation", "Build new MetaConfig backups either blank or seeded from the active mapping source.", FeatureStatus.TESTED, "BackupFileMakerEngine", "BackupFileMakerAndTransferTest")
    addItem("BKM-002", "4-Format Export (JSON/iBackup/InstaAir/HushGram)", bm, "Export", "Export created backups in Standard JSON, iBackup, InstaAir, and HushGram formats.", FeatureStatus.TESTED, "BackupFileMakerEngine", "BackupFileMakerAndTransferTest")
    addItem("BKM-003", "No-Hallucinated-Metadata Guard", bm, "Integrity", "Requires user-provided or imported template values rather than inventing fake versions or IDs.", FeatureStatus.TESTED, "BackupFileMakerEngine", "BackupFileMakerAndTransferTest")
    addItem("BKM-004", "Boolean & Non-Boolean Value Editor", bm, "Editing", "Supports boolean toggles, numeric parameters, strings, and custom parameter values.", FeatureStatus.TESTED, "BackupMakerDialogs", "BackupFileMakerAndTransferTest")
    addItem("BKM-005", "Saved Backup Profiles & Templates", bm, "Profiles", "Save, reload, and duplicate reusable backup maker configurations locally.", FeatureStatus.TESTED, "BackupFileMakerStorage", "BackupFileMakerAndTransferTest")
    addItem("BKM-006", "Large Dataset Performance Optimization", bm, "Performance", "Fast lazy indexing and export pipeline verified with large flag counts.", FeatureStatus.TESTED, "BackupFileMakerViewModel", "BackupFileMakerPerformanceTest")
    addItem("BKM-007", "Batch Multi-Format Export Job", bm, "Export", "Generate Standard JSON, iBackup, InstaAir, and HushGram outputs from one profile simultaneously.", FeatureStatus.PLANNED, "BackupFileMakerEngine", phase = 3)

    // 8. Backup Merge Tool (Target: 300)
    val mg = FeatureModuleId.BACKUP_MERGE
    addItem("BMG-001", "Independent Multi-Backup Merge Engine", mg, "Merge", "Merge two or more backups separately from Mapping Merge with its own models.", FeatureStatus.TESTED, "BackupMergeEngine", "BackupMergeToolAcceptanceTest")
    addItem("BMG-002", "Mixed JSON & iBackup Input Normalization", mg, "Formats", "Accepts JSON-only, iBackup-only, or mixed backup files normalized internally.", FeatureStatus.TESTED, "BackupMergeParserEngine", "BackupMergeToolAcceptanceTest")
    addItem("BMG-003", "JSON or iBackup Output Selection", mg, "Export", "Export merged backup payloads as either Standard JSON or iBackup.", FeatureStatus.TESTED, "BackupMergePreviewAndExport", "BackupMergeToolAcceptanceTest")
    addItem("BMG-004", "Unknown Field & _qe_overrides_ Preservation", mg, "Integrity", "Preserves unknown metadata, original value types, and _qe_overrides_ during merges.", FeatureStatus.TESTED, "BackupMergeEngine", "BackupMergeToolAcceptanceTest")
    addItem("BMG-005", "Conflict Detection & Policy Selector", mg, "Conflicts", "Surfaces duplicate keys and value mismatches with explicit conflict policies before writing.", FeatureStatus.TESTED, "BackupMergeSettingsAndConflicts", "BackupMergeToolAcceptanceTest")
    addItem("BMG-006", "Merge History & Recovery", mg, "History", "Stores merge operation records locally via BackupMergeStorage.", FeatureStatus.TESTED, "BackupMergeStorage", "BackupMergeToolAcceptanceTest")
    addItem("BMG-007", "Category-Scoped Selective Merge Filter", mg, "Filtering", "Include or exclude entire MetaConfig categories per input file during merge.", FeatureStatus.PLANNED, "BackupMergeEngine", phase = 3)

    // 9. iBackup ↔ JSON Converter (Target: 200)
    val cv = FeatureModuleId.IBACKUP_CONVERTER
    addItem("CNV-001", "iBackup to Standard JSON Conversion", cv, "Conversion", "Converts Instagram iBackup format to formatted Standard JSON preserving entries.", FeatureStatus.TESTED, "IBackupConverterEngine", "IBackupConverterEngineTest")
    addItem("CNV-002", "Standard JSON to iBackup Conversion", cv, "Conversion", "Converts Standard JSON payloads back to valid iBackup format.", FeatureStatus.TESTED, "IBackupConverterEngine", "IBackupConverterEngineTest")
    addItem("CNV-003", "JSON Code-to-Name Converter", cv, "Conversion", "Resolves numeric-code JSON backups into readable name-based backups with coverage stats.", FeatureStatus.TESTED, "JsonCodeToNameEngine / CodeToNameAdvancedEngine", "JsonCodeToNameEngineTest")
    addItem("CNV-004", "Metadata, Order & _qe_overrides_ Integrity", cv, "Integrity", "Preserves unknown fields, original types, and _qe_overrides_ without silent drops.", FeatureStatus.TESTED, "IBackupAdvancedEngine", "IBackupConverterEngineTest")
    addItem("CNV-005", "Manifest & Structure Inspector", cv, "Validation", "Validates backup schema structure and surfaces invalid or truncated payloads.", FeatureStatus.TESTED, "IBackupAdvancedEngine", "IBackupConverterEngineTest")
    addItem("CNV-006", "SAF Export & Native Share Sheet", cv, "Export", "Save converted backups via Storage Access Framework or share natively.", FeatureStatus.TESTED, "IBackupConverterScreen", "IBackupConverterEngineTest", perms = "SAF Write")
    addItem("CNV-007", "Batch Multi-File Conversion Queue", cv, "Batch", "Convert a batch of selected JSON/iBackup files with per-file success/error summary.", FeatureStatus.PLANNED, "IBackupAdvancedEngine", phase = 3)
}
