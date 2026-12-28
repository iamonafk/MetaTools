package com.example.data.registry

import com.example.model.FeatureModuleId
import com.example.model.FeatureRecord
import com.example.model.FeatureStatus

/**
 * Audited, non-duplicative feature inventory for Tools, Platform, Local Direct,
 * Themes, Developer Options & Productivity Modules (10–18).
 */
internal fun buildToolModuleRecords(): List<FeatureRecord> = buildList {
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
        phase: Int = 4,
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

    // 10. Import Backup Settings (Target: 250)
    val ib = FeatureModuleId.IMPORT_BACKUP
    addItem("IMP-001", "Paste & File Backup Import Flow", ib, "Import", "Import settings via pasted text or Storage Access Framework document picker.", FeatureStatus.TESTED, "FlagsStudioEngine", "PartAMergeMappingAndBackupProvenanceTest", perms = "SAF Read", phase = 3)
    addItem("IMP-002", "BACKUP Provenance Badge Tracking", ib, "Provenance", "Tracks backup provenance independently from ON/OFF state; manual toggles never fake provenance.", FeatureStatus.TESTED, "BackupProvenanceDialog / FlagsStudioStorage", "PartAMergeMappingAndBackupProvenanceTest", phase = 3)
    addItem("IMP-003", "Unmatched & Invalid Entry Reporting", ib, "Validation", "Reports unmatched codes, duplicates, and malformed entries prior to applying imports.", FeatureStatus.TESTED, "FlagsImportExportDialogs", "PartAMergeMappingAndBackupProvenanceTest", phase = 3)
    addItem("IMP-004", "Pre-Import Configuration Snapshot & Rollback", ib, "Recovery", "Captures current state before applying imported settings so users can roll back cleanly.", FeatureStatus.PLANNED, "FlagsStudioStorage", phase = 3)
    addItem("IMP-005", "Selective Category & SubFlag Import Checkboxes", ib, "Selection", "Apply only chosen categories or individual SubFlags from an imported backup.", FeatureStatus.PLANNED, "FlagsImportExportDialogs", phase = 3)

    // 11. JSON & XML Developer Utilities (Target: 350)
    val jx = FeatureModuleId.JSON_XML_DEV
    addItem("JXD-001", "JSON Formatter & Minifier", jx, "JSON", "Beautify with configurable indentation or minify valid JSON payloads.", FeatureStatus.TESTED, "JsonXmlDevToolsEngine", "AdvancedToolsTest")
    addItem("JXD-002", "JSON Path Finder", jx, "JSON", "Search keys and values across nested JSON returning exact dotted/indexed paths.", FeatureStatus.TESTED, "JsonXmlDevToolsEngine", "AdvancedToolsTest")
    addItem("JXD-003", "JSON Schema Generator (Draft-07)", jx, "JSON", "Infer a Draft-07 JSON Schema document from any sample JSON payload.", FeatureStatus.TESTED, "JsonXmlDevToolsEngine", "AdvancedToolsTest")
    addItem("JXD-004", "JSON Validator Pro (Line/Col & Schema)", jx, "JSON", "Syntax checks with exact line/column locations, nesting warnings, and optional schema validation.", FeatureStatus.TESTED, "JsonXmlDevToolsEngine", "AdvancedToolsTest")
    addItem("JXD-005", "JSON Tree Viewer", jx, "JSON", "Expandable hierarchical node inspector with copyable paths and raw sub-trees.", FeatureStatus.TESTED, "JsonXmlDevToolsEngine", "AdvancedToolsTest")
    addItem("JXD-006", "Multi-Document JSON Compare", jx, "JSON", "Compare baseline and additional JSON documents highlighting added, removed, and changed paths.", FeatureStatus.TESTED, "JsonXmlDevToolsEngine", "AdvancedToolsTest")
    addItem("JXD-007", "XML Viewer & Formatter", jx, "XML", "Parse XML trees via XmlPullParser, inspect attributes, and pretty-print.", FeatureStatus.TESTED, "JsonXmlDevToolsEngine", "AdvancedToolsTest")
    addItem("JXD-008", "XML to JSON Converter", jx, "XML", "Converts XML hierarchies into JSON with explicit limitation notes for attributes/mixed nodes.", FeatureStatus.TESTED, "JsonXmlDevToolsEngine", "AdvancedToolsTest")
    addItem("JXD-009", "JSON to XML Converter", jx, "XML", "Convert structured JSON objects/arrays back into well-formed escaped XML.", FeatureStatus.PLANNED, "JsonXmlDevToolsEngine", phase = 4)
    addItem("JXD-010", "JSON Key Extractor & Array Tools", jx, "JSON", "Extract unique keys, sort array items, flatten nested objects, and deduplicate arrays.", FeatureStatus.PLANNED, "JsonXmlDevToolsEngine", phase = 4)
    addItem("JXD-011", "Base64 Encoder & Decoder", jx, "Encoding", "Standard and URL-safe Base64 encoding/decoding for text and selected files.", FeatureStatus.TESTED, "JsonXmlDevToolsEngine", "AdvancedToolsTest")
    addItem("JXD-012", "Hash Generator (SHA-256/SHA-512/SHA-1/MD5)", jx, "Hashing", "Compute cryptographic and checksum digests for text or files.", FeatureStatus.TESTED, "JsonXmlDevToolsEngine", "AdvancedToolsTest")

    // 12. Instagram Version & Feature Research (Target: 250)
    val ir = FeatureModuleId.IG_RESEARCH
    addItem("IGR-001", "Instagram Version Tracker", ir, "Tracking", "Record and compare user-entered Instagram version builds, notes, and release dates locally.", FeatureStatus.IMPLEMENTED, "InstagramResearchToolsUi / AdvancedToolsStore")
    addItem("IGR-002", "Feature Tracker with Status Lifecycle", ir, "Tracking", "Track discovered features across Testing, Active, Rolled Back, and Archived states.", FeatureStatus.IMPLEMENTED, "InstagramResearchToolsUi / AdvancedToolsStore")
    addItem("IGR-003", "MetaConfig Snapshot History & Diff", ir, "History", "Capture snapshots of the active mapping and diff added/removed flag keys.", FeatureStatus.IMPLEMENTED, "InstagramResearchToolsUi / ToolMappingSnapshotRecord")
    addItem("IGR-004", "Feature Notes Manager", ir, "Notes", "Attach personal observations, SubFlag references, and URLs to specific flag codes.", FeatureStatus.IMPLEMENTED, "InstagramResearchToolsUi / AdvancedToolsStore")
    addItem("IGR-005", "Instagram Build Metadata Comparator", ir, "Comparison", "Compare two pasted JSON or key=value build metadata specs side-by-side.", FeatureStatus.TESTED, "ResearchAndProductivityEngine.compareBuildMetadata", "AdvancedToolsTest")
    addItem("IGR-006", "Flag Category Analyzer & CSV Export", ir, "Analytics", "Compute per-category flag/SubFlag counts and averages with CSV copy export.", FeatureStatus.TESTED, "ResearchAndProductivityEngine.analyzeCategories", "AdvancedToolsTest")
    addItem("IGR-007", "Flag Name Generator", ir, "Utilities", "Generate structured snake_case MetaConfig flag name suggestions from descriptions.", FeatureStatus.TESTED, "ResearchAndProductivityEngine.generateFlagNameSuggestions", "AdvancedToolsTest")
    addItem("IGR-008", "Feature Changelog Maker (Markdown)", ir, "Export", "Compose formatted Markdown changelogs for version releases and flag updates.", FeatureStatus.TESTED, "ResearchAndProductivityEngine.buildChangelogMarkdown", "AdvancedToolsTest")
    addItem("IGR-009", "Automatic Live Instagram API Scraping", ir, "Restrictions", "Automatically fetch private Instagram experiment rollouts or unpublished builds.", FeatureStatus.UNSUPPORTED, "Private Meta endpoints (prohibited)", phase = 1, errorHandling = "MetaTools strictly relies on user-imported files and verified public sources")

    // 13. File Management & Backup Organizer (Target: 250)
    val fm = FeatureModuleId.FILE_MANAGEMENT
    addItem("FLM-001", "Global File Manager & Diagnostics", fm, "Browser", "Inspect mappings and backups, verify SHA-256 digests, and monitor app storage.", FeatureStatus.TESTED, "GlobalFileManagerEngine", "ChangelogExportCenterAndGlobalFileManagerTest")
    addItem("FLM-002", "Backup Organizer Catalog", fm, "Library", "Organize backup records with folders, tags, version labels, dates, and favorites.", FeatureStatus.IMPLEMENTED, "MetaConfigAndBackupToolsUi / AdvancedToolsStore")
    addItem("FLM-003", "Backup Integrity Checker", fm, "Validation", "Validate JSON, iBackup, HushGram, and InstaAir payloads for corruption and key issues.", FeatureStatus.TESTED, "MetaConfigAndBackupToolsEngine.checkBackupIntegrity", "AdvancedToolsTest")
    addItem("FLM-004", "Backup Metadata Editor", fm, "Metadata", "Edit name, author, version, and description inside _metadata while preserving unrelated keys.", FeatureStatus.TESTED, "MetaConfigAndBackupToolsEngine.applyBackupMetadata", "AdvancedToolsTest")
    addItem("FLM-005", "Binary File Hex/ASCII Inspector", fm, "Inspection", "Paged hex/binary/ASCII viewer with byte and UTF-8 text search.", FeatureStatus.TESTED, "MetaConfigAndBackupToolsEngine.formatHexPage", "AdvancedToolsTest")
    addItem("FLM-006", "Duplicate File Finder (SHA-256)", fm, "Storage", "Identify exact byte-identical duplicate files across app-accessible directories.", FeatureStatus.IMPLEMENTED, "MetaConfigAndBackupToolsEngine.findDuplicatesInAppDirs")
    addItem("FLM-007", "Atomic Write & Rolling .bak Recovery", fm, "Safety", "Temp-file write + rename with rolling .bak snapshots in AdvancedToolsStore and FeatureRegistryEngine.", FeatureStatus.TESTED, "AdvancedToolsStore / FeatureRegistryEngine", "AdvancedToolsTest")
    addItem("FLM-008", "All-Files External Storage Scan", fm, "Restrictions", "Broad MANAGE_EXTERNAL_STORAGE scanning across other apps' folders.", FeatureStatus.UNSUPPORTED, "Play Policy / Android Scoped Storage", phase = 1, errorHandling = "Uses zero-permission SAF picker and app-private storage only")

    // 14. Advanced Android Developer Utilities (Target: 350)
    val ad = FeatureModuleId.ANDROID_DEV_UTILS
    addItem("AND-001", "APK Information Viewer (SAF)", ad, "Inspection", "Inspect manifest metadata, ABIs, permissions, and certificate SHA-256 of user-picked APKs without extra permissions.", FeatureStatus.IMPLEMENTED, "AndroidSystemToolsEngine.inspectApkFromUri", perms = "SAF Read")
    addItem("AND-002", "App Permission Viewer (Package Visibility)", ad, "Inspection", "Inspect granted/requested permissions for visible packages respecting Android 11+ visibility.", FeatureStatus.IMPLEMENTED, "AndroidSystemToolsEngine.listVisiblePackagePermissions")
    addItem("AND-003", "Device Information Inspector", ad, "Hardware", "Displays manufacturer, model, Android SDK, ABI, memory, and CPU core details.", FeatureStatus.IMPLEMENTED, "AndroidSystemToolsEngine.collectDeviceInfo")
    addItem("AND-004", "Screen & Refresh Rate Inspector", ad, "Display", "Inspect resolution, density dpi, fontScale, orientation, and supported display refresh rates.", FeatureStatus.IMPLEMENTED, "AndroidSystemToolsEngine.collectScreenInfo")
    addItem("AND-005", "Font Inspector", ad, "Typography", "Browse discovered device fonts with live sample text and scale preview.", FeatureStatus.IMPLEMENTED, "ThemeFontManager / AndroidSystemToolsUi")
    addItem("AND-006", "Bundled Resource Explorer", ad, "Resources", "Preview MetaTools bundled drawables, XML assets, and string resources.", FeatureStatus.IMPLEMENTED, "AndroidSystemToolsEngine.listBundledResources")
    addItem("AND-007", "Layout Previewer Sandbox", ad, "UI", "Interactive viewport width simulator for Compose buttons, chips, and theme tokens.", FeatureStatus.IMPLEMENTED, "AndroidSystemToolsUi")
    addItem("AND-008", "Theme Tester & Palette Preview", ad, "UI", "Inspect light/dark/AMOLED palettes and apply presets with confirmation.", FeatureStatus.IMPLEMENTED, "ThemePresetCatalog / AndroidSystemToolsUi")
    addItem("AND-009", "Animation Curve & Spring Tester", ad, "Motion", "Preview spring damping and tween durations live on interactive controls.", FeatureStatus.IMPLEMENTED, "AndroidSystemToolsUi")
    addItem("AND-010", "App-Private Storage Analyzer", ad, "Storage", "Measure app files, cache, and Direct directories with safe cache-only cleanup.", FeatureStatus.IMPLEMENTED, "AndroidSystemToolsEngine.analyzeAppStorage")
    addItem("AND-011", "Optimal Refresh Rate Controller", ad, "Display", "Selects supported display refresh modes respecting Android/user preferences.", FeatureStatus.IMPLEMENTED, "DisplayRefreshController")
    addItem("AND-012", "Force Unsupported Refresh Rate / Root Tweaks", ad, "Restrictions", "Override hardware display panel timing or kernel sysfs parameters on unrooted devices.", FeatureStatus.UNSUPPORTED, "Android OS hardware restrictions", phase = 1, errorHandling = "Respects Display.Mode values advertised by Android only")
    addItem("AND-013", "QUERY_ALL_PACKAGES Full System Enum", ad, "Restrictions", "Unrestricted listing of every installed package bypassing Android 11+ visibility.", FeatureStatus.UNSUPPORTED, "Google Play Policy restriction", phase = 1, errorHandling = "Strictly respects package visibility without QUERY_ALL_PACKAGES")

    // 15. Direct & MetaTools Users (Target: 200)
    val dr = FeatureModuleId.DIRECT_USERS
    addItem("DIR-001", "Local Direct Messaging Database (Room)", dr, "Messaging", "100% offline local Room database storing conversations, messages, profiles, and error logs.", FeatureStatus.TESTED, "DirectLocalDatabase / DirectRepository", "DirectSystemTest")
    addItem("DIR-002", "MetaTools Users Identity Reuse", dr, "Profiles", "Uses existing MetaTools Users profiles as the single identity source with no separate login.", FeatureStatus.TESTED, "LocalProfileStore / MetaToolsUsersScreen", "DirectSystemTest")
    addItem("DIR-003", "Direct Profile Manager & Privacy Rules", dr, "Profiles", "Edit local profiles and enforce public/private messaging permission rules.", FeatureStatus.TESTED, "DirectPrivacyEvaluator", "DirectSystemTest")
    addItem("DIR-004", "1,000+ Local Direct Controls Registry", dr, "Settings", "Searchable DataStore-backed local Direct preferences across 16 categories.", FeatureStatus.TESTED, "DirectPreferencesRegistry / DirectPreferencesStore", "DirectSystemTest")
    addItem("DIR-005", "Direct Chat Exporter & Backup Manager", dr, "Backup", "Export/restore local conversations and media metadata safely via SAF.", FeatureStatus.TESTED, "DirectBackupEngine", "DirectSystemTest", perms = "SAF Write")
    addItem("DIR-006", "Local Media Organizer & Voice Notes", dr, "Media", "Organize local avatars, photos, videos, thumbs, and voice recordings in app-private storage.", FeatureStatus.TESTED, "DirectMediaManager / DirectVoiceRecorder", "DirectSystemTest")
    addItem("DIR-007", "Profile QR Code Generator", dr, "Discovery", "Generate offline scannable QR cards encoding local MetaTools profile details.", FeatureStatus.IMPLEMENTED, "QrCodeEncoder / DirectAndMetaToolsUtilitiesUi")
    addItem("DIR-008", "Notification Tester", dr, "Alerts", "Trigger local test notifications verifying channel setup and tap deep-links.", FeatureStatus.IMPLEMENTED, "DirectNotificationManager", perms = "POST_NOTIFICATIONS")
    addItem("DIR-009", "Cloud Sync / Remote Push / Online Presence", dr, "Restrictions", "Cross-device remote message delivery, typing indicators, FCM, or Firebase Auth.", FeatureStatus.UNSUPPORTED, "Local-only requirement (no cloud backend)", phase = 1, errorHandling = "Never fakes remote delivery or online status")

    // 16. Themes, Personalization & Settings (Target: 200)
    val th = FeatureModuleId.THEMES_SETTINGS
    addItem("THM-001", "25 Curated Theme Presets", th, "Presets", "AMOLED Black, Default B&W, Minimal White, Graphite Dark, Instagram-inspired, and color themes.", FeatureStatus.TESTED, "ThemePresetCatalog", "ThemeSystemEngineTest")
    addItem("THM-002", "3 Selectable App UI Presets", th, "Layout", "Preset 1 Default, Preset 2 Floating M3 UI, and Preset 3 Non-Floating UI.", FeatureStatus.TESTED, "AppUiPresetController", "AppUiPresetSystemTest")
    addItem("THM-003", "Custom Background Photos & Gradients", th, "Backgrounds", "Zero-permission Photo Picker backgrounds, per-screen overrides, blur, and gradients.", FeatureStatus.TESTED, "ThemeBitmapCache / ThemeViewModel", "ThemeSystemEngineTest")
    addItem("THM-004", "Custom TTF/OTF Font Import & Slot Scales", th, "Typography", "Validate and import local font binaries with per-section font sizing and weight.", FeatureStatus.TESTED, "ThemeFontManager", "ThemeSystemEngineTest")
    addItem("THM-005", "Theme Preset Manager & JSON Import/Export", th, "Management", "Save, duplicate, delete, and export custom theme presets as JSON.", FeatureStatus.TESTED, "ThemeStorageRepository / ThemeEngineController", "ThemeSystemEngineTest")
    addItem("THM-006", "500-Feature Theme Registry Integration", th, "Discovery", "Searchable sub-catalog covering all 20 theme customization categories.", FeatureStatus.TESTED, "ThemeFeatureRegistry", "ThemeSystemEngineTest")
    addItem("THM-007", "Custom Dashboard Builder & Config Inspector", th, "Personalization", "Reorder/toggle dashboard widgets and inspect runtime MetaTools configuration.", FeatureStatus.IMPLEMENTED, "DirectAndMetaToolsUtilitiesUi / AdvancedToolsStore")

    // 17. Developer Options & Diagnostics (Target: 250)
    val dv = FeatureModuleId.DEV_OPTIONS_DIAG
    addItem("DEV-001", "Hidden Long-Press Developer Options Panel", dv, "Access", "Configurable long-press trigger on Home tab plus Ctrl+Shift+D shortcut with PIN gate.", FeatureStatus.TESTED, "DevOptionsScreen / MainActivity", "DevOptionsSystemTest", phase = 5)
    addItem("DEV-002", "2,180+ Developer Options Settings Catalog", dv, "Settings", "Core and extended searchable developer settings with favorites, filters, and undo/redo.", FeatureStatus.TESTED, "DevOptionsRegistry / DevOptionsSearchEngine", "DevOptionsSystemTest", phase = 5)
    addItem("DEV-003", "Performance Diagnostics Dashboard", dv, "Diagnostics", "Inspect heap memory, frame timing hints, mapping load latency, and cache health.", FeatureStatus.TESTED, "PerformanceDiagnosticsManager / DevOptionsDiagnosticsEngine", "DevOptionsSystemTest", phase = 5)
    addItem("DEV-004", "App Activity History Viewer", dv, "Logs", "Local chronological log of advanced tool launches and key actions.", FeatureStatus.IMPLEMENTED, "AdvancedToolsStore / DirectAndMetaToolsUtilitiesUi", phase = 5)
    addItem("DEV-005", "Central Feature Registry & Audit Dashboard", dv, "Inventory", "Real-time honest counts across all 18 modules, duplicate detection, and JSON/MD/CSV audit export.", FeatureStatus.TESTED, "FeatureRegistryEngine / FeatureRegistryDashboardScreen", "FeatureRegistryTest", phase = 1)
    addItem("DEV-006", "Safe Mode & Config Snapshot Restore", dv, "Recovery", "Export, inspect, and safely roll back Developer Options configuration profiles.", FeatureStatus.TESTED, "DevOptionsStorage / DevOptionsViewModel", "DevOptionsSystemTest", phase = 5)
    addItem("DEV-007", "ANR Trace & Kernel Logcat Reading", dv, "Restrictions", "Read system-wide /data/anr traces or other apps' logcat buffers.", FeatureStatus.UNSUPPORTED, "Android READ_LOGS restriction", phase = 1, errorHandling = "Displays in-app diagnostic logs and captured crash state only")

    // 18. Productivity & General Utilities (Target: 200)
    val pr = FeatureModuleId.PRODUCTIVITY_UTILS
    addItem("PRD-001", "User-Triggered Clipboard Manager", pr, "Clipboard", "Captures clipboard entries only on explicit user tap with pin and search.", FeatureStatus.IMPLEMENTED, "SafeClipboardHelper / ProductivityToolsUi")
    addItem("PRD-002", "Line-Level LCS Text Diff", pr, "Text", "Highlights added, removed, and unchanged lines between two pasted texts.", FeatureStatus.TESTED, "ResearchAndProductivityEngine.diffTextLines", "AdvancedToolsTest")
    addItem("PRD-003", "Markdown Editor & Live Preview", pr, "Notes", "Compose Markdown notes with clean formatted preview and SAF export.", FeatureStatus.IMPLEMENTED, "ProductivityToolsUi")
    addItem("PRD-004", "Notes Manager & Code Snippet Manager", pr, "Notes", "Local searchable notes and reusable code/JSON snippets stored atomically.", FeatureStatus.IMPLEMENTED, "AdvancedToolsStore / ProductivityToolsUi")
    addItem("PRD-005", "Regex Tester with Flags & Replacement", pr, "Text", "Live match count, capture groups, case/multiline/dotAll flags, and replacement preview.", FeatureStatus.TESTED, "ResearchAndProductivityEngine.evaluateRegex", "AdvancedToolsTest")
    addItem("PRD-006", "Timestamp & Epoch Converter", pr, "Converters", "Converts Unix seconds/millis and ISO dates with timezone readouts.", FeatureStatus.TESTED, "ResearchAndProductivityEngine.formatTimestampDetails", "AdvancedToolsTest")
    addItem("PRD-007", "Color Code Converter & WCAG Contrast", pr, "Design", "Converts HEX/RGB/RGBA/HSL/HSV and computes contrast ratios on black and white.", FeatureStatus.TESTED, "ResearchAndProductivityEngine.convertColor", "AdvancedToolsTest")
    addItem("PRD-008", "Unit Converter (Data/Display/Time)", pr, "Converters", "Converts bytes (B..GiB), Android display units (dp/sp/px), and time intervals.", FeatureStatus.TESTED, "ResearchAndProductivityEngine", "AdvancedToolsTest")
    addItem("PRD-009", "Offline Pure-Kotlin QR Code Generator", pr, "QR", "ISO/IEC 18004 QR code encoder (Versions 1–10, ECC L/M) rendering crisp PNG bitmaps locally.", FeatureStatus.TESTED, "QrCodeEncoder", "AdvancedToolsTest")
    addItem("PRD-010", "Unified Tools Hub Search & Sort", pr, "Discovery", "Persistent search, Default/A–Z/Recent/Favorites sort, compact cards, and category hide/show.", FeatureStatus.IMPLEMENTED, "ToolsScreen / AdvancedToolsStore")
}
