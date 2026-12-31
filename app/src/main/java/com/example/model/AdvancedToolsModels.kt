package com.example.model

enum class AdvancedToolCategory(
    val id: String,
    val title: String,
    val subtitle: String,
    val defaultExpanded: Boolean = false
) {
    METACONFIG_FLAGS(
        id = "adv_metaconfig_flags",
        title = "MetaConfig & Flags Tools",
        subtitle = "Edit Universal Flags & SubFlags, diff configs, explore hierarchies, analyze relationships, and manage presets"
    ),
    BACKUP_FILES(
        id = "adv_backup_files",
        title = "Backup & File Management",
        subtitle = "Organize archives, validate integrity, edit metadata safely, inspect binaries, and find duplicates"
    ),
    JSON_DEV(
        id = "adv_json_dev",
        title = "JSON & Developer Utilities",
        subtitle = "Format, search paths, generate schemas, validate, inspect trees, compare JSON/XML, Base64, and hashes"
    ),
    INSTAGRAM_RESEARCH(
        id = "adv_ig_research",
        title = "Instagram Research Tools",
        subtitle = "Track versions & features, keep config history & notes, analyze categories, generate changelogs, and collect flags"
    ),
    PRODUCTIVITY(
        id = "adv_productivity",
        title = "Productivity Tools",
        subtitle = "Clipboard history, text diff, Markdown editor, notes, snippets, regex, timestamps, colors, units, and QR codes"
    ),
    ANDROID_SYSTEM(
        id = "adv_android_system",
        title = "Advanced Android Tools",
        subtitle = "Inspect APKs, visible app permissions, device & screen specs, fonts, resources, layouts, themes, motion, and storage"
    ),
    DIRECT_METATOOLS(
        id = "adv_direct_metatools",
        title = "Direct & MetaTools Utilities",
        subtitle = "Manage local Direct profiles, export/backup chats, organize media, test alerts, QR profile cards, themes, and dashboard"
    )
}

enum class ToolsHubSortMode(val label: String) {
    DEFAULT("Default"),
    ALPHABETICAL("A–Z"),
    RECENT("Recent"),
    FAVORITES("Favorites")
}

enum class AdvancedToolId(
    val key: String,
    val category: AdvancedToolCategory,
    val title: String,
    val shortDescription: String,
    val detailedHelp: String,
    val keywords: String
) {
    // 1. MetaConfig & Flags Tools (5)
    METACONFIG_EDITOR(
        "metaconfig_editor", AdvancedToolCategory.METACONFIG_FLAGS,
        "MetaConfig Editor",
        "Edit Universal Flags and SubFlags with names, Stable IDs, values, ordering, validation, and preview.",
        "Load a MetaConfig JSON payload or start from the active mapping source. Edit Universal Flag names, Stable IDs, SubFlag IDs, values, and order. Every change is validated and previewed before exporting via Storage Access Framework. Original files are never overwritten without confirmation.",
        "metaconfig editor universal subflag stable id values order preview"
    ),
    FLAG_DIFF_VIEWER(
        "flag_diff_viewer", AdvancedToolCategory.METACONFIG_FLAGS,
        "Flag Diff Viewer",
        "Compare two flag configurations and highlight additions, removals, modifications, and unchanged entries.",
        "Import or paste Configuration A and Configuration B (JSON or iBackup). Highlights added, removed, modified, and unchanged flag entries with exact before/after values. Supports filtering by change type and exporting the diff report.",
        "flag diff viewer compare added removed modified unchanged"
    ),
    UNIVERSAL_FLAG_EXPLORER(
        "universal_flag_explorer", AdvancedToolCategory.METACONFIG_FLAGS,
        "Universal Flag Explorer",
        "Searchable explorer for all Universal Flags, categories, codes, names, and SubFlags in the active mapping.",
        "Uses the single active MetaTools Mapping Source directly without creating duplicate databases. Filter by category, sort by name/code/SubFlag count, inspect nested SubFlags, copy identifiers, or jump straight to personal notes.",
        "universal flag explorer search categories codes subflags mapping"
    ),
    FLAG_DEPENDENCY_ANALYZER(
        "flag_dependency_analyzer", AdvancedToolCategory.METACONFIG_FLAGS,
        "Flag Dependency Analyzer",
        "Identify real shared-prefix groups, category relationships, duplicate IDs, and potential conflicts.",
        "Analyzes only verified relationships present in the active mapping source and optional loaded backup (same parent flag, shared code/prefix clusters, duplicate SubFlag codes, conflicting value types). Does not invent unsupported runtime dependencies.",
        "flag dependency analyzer relationships conflicts duplicates prefixes"
    ),
    FLAG_PRESET_MANAGER(
        "flag_preset_manager", AdvancedToolCategory.METACONFIG_FLAGS,
        "Flag Preset Manager",
        "Create, edit, duplicate, organize, export, import, and restore reusable flag collections and presets.",
        "Store reusable flag collections locally in app-private storage with recovery snapshots before restore. Export or import preset packs as JSON via SAF and duplicate presets for safe experimentation.",
        "flag preset manager collection export import duplicate restore"
    ),

    // 2. Backup & File Management Tools (5)
    BACKUP_ORGANIZER(
        "backup_organizer", AdvancedToolCategory.BACKUP_FILES,
        "Backup Organizer",
        "Organize backup records by folder, category, tags, name, version, date, and favorites.",
        "Maintain an organized local catalog of your MetaConfig backup files with folders, tags, version labels, favorites, and search. Deleting an entry from the organizer does not delete external user files.",
        "backup organizer folders tags versions dates favorites"
    ),
    BACKUP_INTEGRITY_CHECKER(
        "backup_integrity_checker", AdvancedToolCategory.BACKUP_FILES,
        "Backup Integrity Checker",
        "Validate JSON, iBackup, HushGram, and InstaAir structures for corruption, missing fields, and invalid values.",
        "Import or paste a backup file to inspect syntax, top-level structure, `_qe_overrides_` preservation, value types, duplicate keys, and incomplete entries. Generates an exportable validation report.",
        "backup integrity checker validate json ibackup hushgram instaair corruption"
    ),
    BACKUP_METADATA_EDITOR(
        "backup_metadata_editor", AdvancedToolCategory.BACKUP_FILES,
        "Backup Metadata Editor",
        "Safely edit backup name, author, version, and description without altering unrelated flag data.",
        "Parses supported JSON backups, preserves all unknown fields, original value types, and `_qe_overrides_`, lets you edit metadata keys, previews the exact diff, and saves a validated copy via SAF.",
        "backup metadata editor name author version description safe"
    ),
    BINARY_FILE_INSPECTOR(
        "binary_file_inspector", AdvancedToolCategory.BACKUP_FILES,
        "Binary File Inspector",
        "Read-only hexadecimal, binary, and ASCII viewer with offsets, byte search, and file summary.",
        "Pick any file through Storage Access Framework to inspect bytes read-only with hexadecimal, binary, and ASCII columns, paginated offsets, and hex/text search. Large files are sampled in pages for stability.",
        "binary file inspector hex ascii offsets read only search"
    ),
    DUPLICATE_FILE_FINDER(
        "duplicate_file_finder", AdvancedToolCategory.BACKUP_FILES,
        "Duplicate File Finder",
        "Find identical files using SHA-256 hashes and content comparison with manual review before deletion.",
        "Scans MetaTools-accessible folders and any user-selected SAF files for exact byte-level duplicates using SHA-256 plus byte comparison. Review each group carefully; files are only deleted after explicit confirmation.",
        "duplicate file finder sha256 identical hash review delete"
    ),

    // 3. JSON & Developer Utilities (11)
    JSON_VIEWER_PRO(
        "json_viewer_pro", AdvancedToolCategory.JSON_DEV,
        "JSON Viewer Pro",
        "Dedicated high-speed JSON viewer & editor with lazy tree, raw line numbers, path search, validation, diagnostics, schema, and CSV/XML export.",
        "Open any JSON or MetaConfig backup directly from File Manager, Android Open With, clipboard, or file picker. Features 320+ capabilities across virtualized tree navigation, advanced search & regex filters, JSONPath jumping, duplicate-key diagnostics, formatting, sorting, Draft-07 schema checks, stats, and CSV/XML conversion.",
        "json viewer pro tree editor backup metaconfig path search validate format minify schema csv xml"
    ),
    JSON_FORMATTER(
        "json_formatter", AdvancedToolCategory.JSON_DEV,
        "JSON Formatter",
        "Beautify or minify JSON with customizable indentation (2, 4, or tabs), validation, copy, and export.",
        "Paste or import JSON via SAF. Beautify with 2-space, 4-space, or tab indentation, or minify to a compact single line. Preserves key order and supports Undo/Redo before copying or exporting.",
        "json formatter beautify minify indent pretty print"
    ),
    JSON_PATH_FINDER(
        "json_path_finder", AdvancedToolCategory.JSON_DEV,
        "JSON Path Finder",
        "Search keys or values and display exact JSON paths (e.g., $.flags[0].name).",
        "Enter a JSON document and search by key name or value fragment. Displays every matching exact JSONPath expression with value preview, type badge, and one-tap copy.",
        "json path finder jsonpath search keys values"
    ),
    JSON_SCHEMA_GENERATOR(
        "json_schema_generator", AdvancedToolCategory.JSON_DEV,
        "JSON Schema Generator",
        "Generate a Draft-07 compatible JSON Schema automatically from any valid JSON document.",
        "Infers object properties, required keys, array item types, and primitive types (string, integer, number, boolean, null) from your sample JSON. Copy or export the generated `.schema.json`.",
        "json schema generator draft07 types infer"
    ),
    JSON_VALIDATOR_PRO(
        "json_validator_pro", AdvancedToolCategory.JSON_DEV,
        "JSON Validator Pro",
        "Syntax, structure, value-type, and optional JSON Schema validation with line/column diagnostics.",
        "Checks strict JSON syntax with exact line/column error locations, detects duplicate keys inside objects, checks nesting depth, and optionally validates against a pasted JSON Schema.",
        "json validator pro syntax schema error line column duplicate keys"
    ),
    JSON_TREE_VIEWER(
        "json_tree_viewer", AdvancedToolCategory.JSON_DEV,
        "JSON Tree Viewer",
        "Expandable interactive tree for nested objects and arrays with search, copy, and path navigation.",
        "Browse large nested JSON structures lazily by expanding or collapsing nodes. Search keys/values, view exact path breadcrumbs, and copy any node's path or raw JSON.",
        "json tree viewer expand collapse nested nodes search copy"
    ),
    JSON_COMPARE(
        "json_compare", AdvancedToolCategory.JSON_DEV,
        "JSON Compare",
        "Compare two or more JSON documents side-by-side and inspect structured path-level differences.",
        "Add JSON A, JSON B, and optional additional documents to compare against the baseline. Lists added, removed, and changed JSON paths with exact type and value comparisons.",
        "json compare multi document diff added removed changed"
    ),
    XML_VIEWER(
        "xml_viewer", AdvancedToolCategory.JSON_DEV,
        "XML Viewer",
        "Format XML cleanly with collapsible nodes, attribute inspection, and tag/attribute search.",
        "Paste or import XML documents (e.g., Android manifests, layouts, strings). Formats indentation, displays element attributes, lets you collapse nodes, and searches across tags and text.",
        "xml viewer format collapsible attributes search"
    ),
    XML_TO_JSON(
        "xml_to_json", AdvancedToolCategory.JSON_DEV,
        "XML to JSON Converter",
        "Convert supported XML elements and attributes into structured JSON with conversion notes.",
        "Converts XML tags, attributes (`@attributes`), repeated sibling arrays, and text nodes (`#text`) into valid JSON. Clearly reports any skipped processing instructions, comments, or namespace limitations.",
        "xml to json converter attributes elements"
    ),
    BASE64_TOOL(
        "base64_tool", AdvancedToolCategory.JSON_DEV,
        "Base64 Encoder/Decoder",
        "Encode or decode Base64 text and files with standard or URL-safe alphabets.",
        "Supports UTF-8 text encoding/decoding and SAF file-to-Base64 or Base64-to-file export. Choose Standard, No-Wrap, or URL-Safe variants with instant validation.",
        "base64 encoder decoder text file url-safe"
    ),
    HASH_GENERATOR(
        "hash_generator", AdvancedToolCategory.JSON_DEV,
        "Hash Generator",
        "Compute SHA-256, SHA-512, SHA-1, and MD5 hashes for text or files with checksum verification.",
        "Generates cryptographic digests locally off the main thread for pasted text or SAF-selected files. Paste an expected checksum to verify exact match (case-insensitive).",
        "hash generator sha256 sha512 sha1 md5 checksum verify"
    ),

    // 4. Instagram Research Tools (10)
    IG_VERSION_TRACKER(
        "ig_version_tracker", AdvancedToolCategory.INSTAGRAM_RESEARCH,
        "Instagram Version Tracker",
        "Track user-managed Instagram version records, build numbers, release notes, and comparisons.",
        "Log Instagram builds you research locally (version, build code, channel, release notes, date). Select any two versions to compare notes and recorded metadata. No external scraping.",
        "instagram version tracker build release notes compare"
    ),
    IG_FEATURE_TRACKER(
        "ig_feature_tracker", AdvancedToolCategory.INSTAGRAM_RESEARCH,
        "Feature Tracker",
        "Manage feature records with statuses: New, Testing, Available, Rolled Out, Updated, and Removed.",
        "Organize researched Instagram features with category, status pill, linked flag codes, notes, and last-updated timestamp. Filter by status and export your tracker as JSON or Markdown.",
        "feature tracker status new testing available rolled out removed"
    ),
    METACONFIG_HISTORY(
        "metaconfig_history", AdvancedToolCategory.INSTAGRAM_RESEARCH,
        "MetaConfig History",
        "Save historical snapshots of the active mapping source and compare changes between snapshots.",
        "Creates lightweight local snapshots (flag codes, names, categories, SubFlag counts) from your active mapping source. Compare any two snapshots to see added, removed, and renamed flags.",
        "metaconfig history snapshot timeline compare versions"
    ),
    FEATURE_NOTES_MANAGER(
        "feature_notes_manager", AdvancedToolCategory.INSTAGRAM_RESEARCH,
        "Feature Notes Manager",
        "Attach personal notes, descriptions, references, and observations to Universal Flags and SubFlags.",
        "Search flags from the active mapping source and attach structured research notes, reference URLs, and tags. Saved locally with export/import support.",
        "feature notes manager universal subflag research references"
    ),
    IG_BUILD_COMPARATOR(
        "ig_build_comparator", AdvancedToolCategory.INSTAGRAM_RESEARCH,
        "Instagram Build Comparator",
        "Compare two user-provided Instagram build metadata blocks or JSON specs side by side.",
        "Paste or import key-value build metadata (version, versionCode, ABI, minSdk, targetSdk, package info, or JSON) for Build A and Build B to view exact differences.",
        "instagram build comparator metadata apk version diff"
    ),
    FLAG_CATEGORY_ANALYZER(
        "flag_category_analyzer", AdvancedToolCategory.INSTAGRAM_RESEARCH,
        "Flag Category Analyzer",
        "Generate category-wise statistics, flag counts, SubFlag counts, and visual distribution bars.",
        "Reads directly from the active mapping source to compute exact Universal Flag counts, SubFlag counts, average SubFlags per flag, largest categories, and exportable CSV/Markdown summaries.",
        "flag category analyzer stats counts subflags distribution"
    ),
    SUBFLAG_CODE_FINDER(
        "subflag_code_finder", AdvancedToolCategory.INSTAGRAM_RESEARCH,
        "SubFlag Code Finder",
        "Search numeric SubFlag IDs or names to locate their parent Universal Flag via the active mapping.",
        "Instant O(1)/indexed lookup across the active MetaTools Mapping Source. Displays parent Universal Flag name, Stable ID, category, and sibling count with one-tap copy.",
        "subflag code finder parent universal id lookup"
    ),
    FLAG_NAME_GENERATOR(
        "flag_name_generator", AdvancedToolCategory.INSTAGRAM_RESEARCH,
        "Flag Name Generator",
        "Generate readable snake_case, PascalCase, and descriptive flag names without altering mappings.",
        "Describe a feature in plain language (plus optional area prefix like ig_reels) and get consistent naming candidates following Android/MetaConfig conventions. Never modifies your mapping files automatically.",
        "flag name generator suggest readable snake_case description"
    ),
    FEATURE_CHANGELOG_MAKER(
        "feature_changelog_maker", AdvancedToolCategory.INSTAGRAM_RESEARCH,
        "Feature Changelog Maker",
        "Create category-wise changelogs with app name, version, new flags, updated SubFlags, and removals.",
        "Compose structured Markdown or plain-text release changelogs organized by category with editable app name, version number, new flags, updated SubFlags, and removed entries. Copy, share, or export via SAF.",
        "feature changelog maker markdown release notes version"
    ),
    FLAG_COLLECTION_MANAGER(
        "flag_collection_manager", AdvancedToolCategory.INSTAGRAM_RESEARCH,
        "Flag Collection Manager",
        "Create, save, edit, organize, import, export, and share personal Universal/SubFlag collections.",
        "Group favorite Universal Flags and SubFlags into named collections with descriptions and tags. Export/import JSON collections via SAF or share formatted summaries.",
        "flag collection manager group save export import share"
    ),

    // 5. Productivity Tools (10)
    CLIPBOARD_MANAGER(
        "clipboard_manager", AdvancedToolCategory.PRODUCTIVITY,
        "Clipboard Manager",
        "Locally saved clipboard history with search, pinning, favorites, copy, and manual deletion.",
        "Respects Android clipboard privacy rules: clipboard content is only captured when you tap 'Capture Clipboard' while MetaTools is open in the foreground. Supports SafeClipboardHelper Binder limits, pinning, favorites, and clearing.",
        "clipboard manager history pin favorite copy privacy"
    ),
    TEXT_DIFF(
        "text_diff", AdvancedToolCategory.PRODUCTIVITY,
        "Text Diff",
        "Compare two text documents line by line and highlight additions, removals, and unchanged lines.",
        "Paste or import Document A and Document B. Computes exact line-by-line additions, removals, and context with line numbers and an exportable unified diff report.",
        "text diff compare lines added removed unified"
    ),
    MARKDOWN_EDITOR(
        "markdown_editor", AdvancedToolCategory.PRODUCTIVITY,
        "Markdown Editor",
        "Write Markdown with formatting toolbar, live rendered preview, word count, and SAF export.",
        "Supports headings, bold, italic, inline code, fenced code blocks, bullet lists, quotes, dividers, and links. Switch seamlessly between Edit, Preview, and Split tabs and save `.md` files.",
        "markdown editor preview formatting export md"
    ),
    NOTES_MANAGER(
        "notes_manager", AdvancedToolCategory.PRODUCTIVITY,
        "Notes Manager",
        "Organize developer notes, project documentation, and references with tags, pinning, and export.",
        "Create, edit, search, pin, tag, and export local notes. Confirmation is required before deleting any note. All data stays strictly in app-private storage.",
        "notes manager docs tags pin search export"
    ),
    SNIPPET_MANAGER(
        "snippet_manager", AdvancedToolCategory.PRODUCTIVITY,
        "Snippet Manager",
        "Store, categorize, search, copy, edit, and export reusable code snippets (Kotlin, JSON, XML, Bash).",
        "Keep frequently used code snippets, JSON templates, regex patterns, and shell commands organized by language with one-tap copy, undo/redo edits, and JSON export.",
        "snippet manager code kotlin json xml bash copy export"
    ),
    REGEX_TESTER(
        "regex_tester", AdvancedToolCategory.PRODUCTIVITY,
        "Regex Tester",
        "Validate regular expressions, inspect match groups, highlight matches, and preview replacements.",
        "Includes case-insensitive, multiline, and dot-all flags, exact group breakdown, highlighted match preview, replacement testing, and safe syntax error reporting with sample presets.",
        "regex tester pattern match replace groups highlight"
    ),
    TIMESTAMP_CONVERTER(
        "timestamp_converter", AdvancedToolCategory.PRODUCTIVITY,
        "Timestamp Converter",
        "Convert between Unix seconds/milliseconds, UTC, ISO-8601, and local date/time formats.",
        "Bidirectional converter with live 'Use Current Time' button, relative time delta, day-of-year, leap year indicator, and timezone display.",
        "timestamp converter unix epoch utc iso8601 date time"
    ),
    COLOR_CODE_CONVERTER(
        "color_code_converter", AdvancedToolCategory.PRODUCTIVITY,
        "Color Code Converter",
        "Convert between HEX, RGB, RGBA, HSL, and HSV color codes with live visual preview and copy.",
        "Accepts `#RRGGBB`, `#AARRGGBB`, or slider adjustments. Computes accurate RGB, RGBA, HSL, HSV, luminance, and contrast ratio against pure black and white.",
        "color code converter hex rgb rgba hsl hsv contrast"
    ),
    UNIT_CONVERTER(
        "unit_converter", AdvancedToolCategory.PRODUCTIVITY,
        "Unit Converter",
        "Convert developer data sizes (B/KB/MB/GB/KiB/MiB), screen units (dp/sp/px), time, and speeds.",
        "Quick, accurate bidirectional conversions tailored for Android developers using real display density for dp/sp/px plus SI vs binary byte units, duration, and bandwidth.",
        "unit converter bytes kb mb dp sp px time bandwidth"
    ),
    QR_CODE_GENERATOR(
        "qr_code_generator", AdvancedToolCategory.PRODUCTIVITY,
        "QR Code Generator",
        "Generate real scannable QR codes from text or URLs with preview, error correction, and PNG export.",
        "Uses a pure-Kotlin ISO/IEC 18004 QR encoder (Versions 1–10, ECC L/M) with zero external network calls. Preview live and export high-resolution PNG images via Storage Access Framework.",
        "qr code generator png export scannable url text"
    ),

    // 6. Advanced Android Tools (10)
    APK_INFO_VIEWER(
        "apk_info_viewer", AdvancedToolCategory.ANDROID_SYSTEM,
        "APK Information Viewer",
        "Inspect user-selected APK files: package, label, version, SDKs, ABIs, permissions, and signing cert.",
        "Uses Android Storage Access Framework to pick an APK safely without broad storage permissions. Copies briefly to cache, parses via PackageManager, displays details, and removes the temp copy automatically.",
        "apk information viewer package version sdk permissions signature abi"
    ),
    APP_PERMISSION_VIEWER(
        "app_permission_viewer", AdvancedToolCategory.ANDROID_SYSTEM,
        "App Permission Viewer",
        "Inspect requested and granted permissions for packages visible to MetaTools on this device.",
        "Respects Android 11+ package visibility rules (no `QUERY_ALL_PACKAGES`). Displays MetaTools and any OS-visible packages with granted vs requested permission badges and search.",
        "app permission viewer installed packages granted requested"
    ),
    DEVICE_INFORMATION(
        "device_information", AdvancedToolCategory.ANDROID_SYSTEM,
        "Device Information",
        "View Android version, API level, model, manufacturer, CPU ABIs, memory class, and hardware info.",
        "Reads live system values from `Build`, `ActivityManager`, `Runtime`, and `PackageManager` system features. Export a formatted summary text report via share or copy.",
        "device information android api model cpu abi memory hardware"
    ),
    SCREEN_INFORMATION(
        "screen_information", AdvancedToolCategory.ANDROID_SYSTEM,
        "Screen Information",
        "Inspect screen resolution, density, DPI, refresh rates, diagonal size, and WindowMetrics.",
        "Uses supported Android `DisplayManager`, `Display`, and `DisplayMetrics` APIs to inspect resolution, supported refresh rates, HDR capability, density buckets, and orientation.",
        "screen information resolution density dpi refresh rate display"
    ),
    FONT_INSPECTOR(
        "font_inspector", AdvancedToolCategory.ANDROID_SYSTEM,
        "Font Inspector",
        "Preview app-accessible fonts and system typefaces with editable sample text, size, and weights.",
        "Lists built-in MetaTools fonts and discoverable system fonts via `ThemeFontManager`. Adjust sample text, font size, letter spacing, and weight to compare legibility side by side.",
        "font inspector typography preview weights system fonts"
    ),
    RESOURCE_EXPLORER(
        "resource_explorer", AdvancedToolCategory.ANDROID_SYSTEM,
        "Resource Explorer",
        "Browse permitted MetaTools drawables, XML resources, strings, and theme color tokens.",
        "Read-only inspector of MetaTools' own bundled app resources (strings, drawables, color tokens, XML metadata) including exact resource names and live visual previews.",
        "resource explorer drawable xml strings colors assets"
    ),
    LAYOUT_PREVIEWER(
        "layout_previewer", AdvancedToolCategory.ANDROID_SYSTEM,
        "Layout Previewer",
        "Preview reusable MetaTools Material 3 UI components, cards, chips, inputs, and spacing guides.",
        "Interactive sandbox showing real Compose cards, buttons, chips, pills, empty states, and spacing metrics under the active MetaTools theme and UI preset with optional width simulation.",
        "layout previewer components cards spacing responsive sandbox"
    ),
    THEME_TESTER(
        "theme_tester", AdvancedToolCategory.ANDROID_SYSTEM,
        "Theme Tester",
        "Compare AMOLED, Dark, Light, Graphite, Instagram, and other built-in themes live.",
        "Preview palette swatches, contrast ratios, typography, and sample cards side-by-side across all supported `ThemePresetId` entries. Apply any preset directly with confirmation.",
        "theme tester amoled dark light graphite instagram presets compare"
    ),
    ANIMATION_TESTER(
        "animation_tester", AdvancedToolCategory.ANDROID_SYSTEM,
        "Animation Tester",
        "Preview Compose transitions, springs, easing curves, durations, and interactive motion.",
        "Trigger live scale, slide, fade, rotation, and spring animations with configurable duration (100–1200ms) and easing curves. Respects reduced-motion accessibility preferences.",
        "animation tester spring easing duration motion transition"
    ),
    STORAGE_ANALYZER(
        "storage_analyzer", AdvancedToolCategory.ANDROID_SYSTEM,
        "Storage Analyzer",
        "Inspect MetaTools-accessible storage, DBs, backups, Direct media, cache, and safe cleanup.",
        "Scans ONLY MetaTools app-private directories (`filesDir`, `cacheDir`, databases, Direct media, tool data). No broad storage permissions requested. Offers confirmation-guarded cache cleanup.",
        "storage analyzer size cache database backups direct cleanup"
    ),

    // 7. Direct & MetaTools Utilities (10)
    DIRECT_PROFILE_MANAGER(
        "direct_profile_manager", AdvancedToolCategory.DIRECT_METATOOLS,
        "Direct Profile Manager",
        "View and manage local MetaTools Users profiles synced with Direct — no cloud accounts.",
        "Lists local profiles stored in `DirectLocalDatabase` and the primary `LocalProfileStore` identity. Switch visibility, inspect bios/handles, or create new local test profiles safely.",
        "direct profile manager local users identity handles privacy"
    ),
    CHAT_EXPORTER(
        "chat_exporter", AdvancedToolCategory.DIRECT_METATOOLS,
        "Chat Exporter",
        "Export local Direct conversations in text or JSON format with optional attachment metadata.",
        "Reads from the separate local Direct Room database (`metatools_direct_local.db`). Choose format, toggle attachment paths/metadata redaction, preview output, and export via SAF.",
        "chat exporter direct conversation json txt privacy"
    ),
    CHAT_BACKUP_MANAGER(
        "chat_backup_manager", AdvancedToolCategory.DIRECT_METATOOLS,
        "Chat Backup Manager",
        "Create, validate, inspect, import, restore, and share standalone Direct `.mtdirect.zip` backups.",
        "Uses `DirectBackupEngine` exclusively so Instagram MetaConfig backups are never touched or mixed. Supports SHA-256 checksum validation, import preview, and optional media inclusion.",
        "chat backup manager direct zip restore validate sha256"
    ),
    MEDIA_ORGANIZER(
        "media_organizer", AdvancedToolCategory.DIRECT_METATOOLS,
        "Media Organizer",
        "Browse local Direct photos, videos, and voice attachments with filters and storage totals.",
        "Inspects app-private Direct media folders (`direct_media`, `direct_voice`, `direct_thumbs`, `direct_avatars`), filters by type, detects missing/orphaned files, and shows byte totals.",
        "media organizer photos videos voice direct storage orphan"
    ),
    NOTIFICATION_TESTER(
        "notification_tester", AdvancedToolCategory.DIRECT_METATOOLS,
        "Notification Tester",
        "Test local Android notifications, channels, lock-screen redaction, sound, and permission flow.",
        "Inspects real `POST_NOTIFICATIONS` permission and registered MetaTools notification channels. Fire a local diagnostic notification or open Android notification settings directly.",
        "notification tester channels permission lockscreen sound vibration"
    ),
    PROFILE_QR_GENERATOR(
        "profile_qr_generator", AdvancedToolCategory.DIRECT_METATOOLS,
        "Profile QR Generator",
        "Generate a scannable QR code from permitted local MetaTools profile details.",
        "Builds a clean offline profile card payload (display name, optional @username, optional bio) from `LocalProfileStore`. Never includes private device paths or hidden data. Exports PNG via SAF.",
        "profile qr generator username local identity card png"
    ),
    APP_ACTIVITY_HISTORY(
        "app_activity_history", AdvancedToolCategory.DIRECT_METATOOLS,
        "App Activity History",
        "Review recent local tool operations, imports, exports, backups, and config changes.",
        "Displays a chronological log of user-accessible MetaTools operations recorded locally on this device. Search by module or type, export as JSON, or clear after confirmation.",
        "app activity history log recent imports exports operations"
    ),
    THEME_PRESET_MANAGER(
        "theme_preset_manager", AdvancedToolCategory.DIRECT_METATOOLS,
        "Theme Preset Manager",
        "Save, duplicate, export, import, rename, and restore MetaTools custom theme presets.",
        "Connects directly to `ThemeEngineController` and `ThemeStorageRepository` to back up, share, import, duplicate, or restore custom themes without losing built-in presets.",
        "theme preset manager save duplicate export import restore"
    ),
    CUSTOM_DASHBOARD_BUILDER(
        "custom_dashboard_builder", AdvancedToolCategory.DIRECT_METATOOLS,
        "Custom Dashboard Builder",
        "Arrange widgets, stats, shortcuts, favorite tools, and diagnostic cards on a custom dashboard.",
        "Toggle, reorder, and customize dashboard cards showing live mapping stats, Direct counts, storage totals, quick tool shortcuts, and favorites. Persisted locally.",
        "custom dashboard builder widgets stats shortcuts reorder"
    ),
    APP_CONFIGURATION_INSPECTOR(
        "app_config_inspector", AdvancedToolCategory.DIRECT_METATOOLS,
        "App Configuration Inspector",
        "Inspect active mapping source, app version, theme settings, UI preset, and module preferences.",
        "Read-only summary of MetaTools runtime configuration (`v4.14.97`), active mapping source, theme preset, UI preset, Tools hub preferences, and safe local toggles.",
        "app configuration inspector version mapping theme preferences"
    );

    companion object {
        fun fromKey(key: String?): AdvancedToolId? =
            entries.firstOrNull { it.key == key }
    }
}

data class ToolsHubPreferences(
    val favoriteToolKeys: Set<String> = emptySet(),
    val pinnedToolKeys: Set<String> = emptySet(),
    val recentToolTimestamps: Map<String, Long> = emptyMap(),
    val hiddenCategoryIds: Set<String> = emptySet(),
    val compactMode: Boolean = false,
    val showQuickAccess: Boolean = true,
    val dashboardWidgets: List<CustomDashboardWidget> = CustomDashboardWidget.defaults()
)

data class CustomDashboardWidget(
    val id: String,
    val title: String,
    val enabled: Boolean,
    val order: Int
) {
    companion object {
        fun defaults(): List<CustomDashboardWidget> = listOf(
            CustomDashboardWidget("mapping_stats", "Active Mapping Stats", true, 0),
            CustomDashboardWidget("favorite_tools", "Favorite Tools Quick Launch", true, 1),
            CustomDashboardWidget("recent_tools", "Recently Used Tools", true, 2),
            CustomDashboardWidget("direct_summary", "Local Direct Summary", true, 3),
            CustomDashboardWidget("storage_summary", "App Storage Overview", true, 4),
            CustomDashboardWidget("activity_feed", "Recent Activity Feed", true, 5)
        )
    }
}

data class FlagPresetRecord(
    val id: String,
    val name: String,
    val description: String,
    val tags: List<String> = emptyList(),
    val entriesJson: String = "{}",
    val entryCount: Int = 0,
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class BackupCatalogRecord(
    val id: String,
    val name: String,
    val folder: String = "General",
    val category: String = "Instagram",
    val version: String = "",
    val tags: List<String> = emptyList(),
    val format: String = "JSON",
    val sizeBytes: Long = 0L,
    val notes: String = "",
    val isFavorite: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class IgVersionRecord(
    val id: String,
    val version: String,
    val buildCode: String = "",
    val channel: String = "Stable",
    val releaseDate: String = "",
    val notes: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

enum class TrackedFeatureStatus(val label: String) {
    NEW("New"),
    TESTING("Testing"),
    AVAILABLE("Available"),
    ROLLED_OUT("Rolled Out"),
    UPDATED("Updated"),
    REMOVED("Removed");

    companion object {
        fun fromRaw(raw: String?): TrackedFeatureStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true) } ?: NEW
    }
}

data class FeatureTrackerRecord(
    val id: String,
    val title: String,
    val category: String = "General",
    val status: TrackedFeatureStatus = TrackedFeatureStatus.NEW,
    val linkedFlag: String = "",
    val notes: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class ToolMappingSnapshotRecord(
    val id: String,
    val label: String,
    val sourceName: String,
    val flagCount: Int,
    val subFlagCount: Int,
    val flagKeys: List<String>,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class FeatureNoteRecord(
    val id: String,
    val flagCode: String,
    val flagName: String,
    val subFlagCode: String = "",
    val note: String,
    val reference: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class FlagCollectionRecord(
    val id: String,
    val name: String,
    val description: String = "",
    val items: List<String> = emptyList(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class ClipboardHistoryRecord(
    val id: String,
    val text: String,
    val label: String = "Copied Text",
    val isPinned: Boolean = false,
    val isFavorite: Boolean = false,
    val capturedAtMs: Long = System.currentTimeMillis()
)

data class DevNoteRecord(
    val id: String,
    val title: String,
    val body: String,
    val tags: List<String> = emptyList(),
    val isPinned: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class CodeSnippetRecord(
    val id: String,
    val title: String,
    val language: String = "JSON",
    val code: String,
    val description: String = "",
    val isFavorite: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class ToolActivityRecord(
    val id: String,
    val toolId: String,
    val action: String,
    val detail: String,
    val timestampMs: Long = System.currentTimeMillis()
)
