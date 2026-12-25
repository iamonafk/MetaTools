package com.example.data.devoptions

import com.example.model.DevCategoryGroup

internal fun buildExtendedCatalogPart2(b: DevCatalogBuilder) {
    fun DevCategoryScope.toolSuite(
        prefix: String,
        scopeLabel: String,
        toggles: List<Pair<String, String>>,
        modeOptions: List<String>,
        numLabel: String,
        numDefault: Int = 50,
        numUnit: String = "items",
        actionKey: String? = null,
        actionTitle: String? = null,
        actionId: String? = null
    ) {
        toggles.forEachIndexed { idx, (k, desc) ->
            sw(k, desc.substringBefore(" — "), desc, def = idx < 3, scope = scopeLabel)
        }
        dd("${prefix}_mode", "$scopeLabel Mode", "Operational mode for $scopeLabel.", modeOptions, modeOptions.first(), scope = scopeLabel)
        num("${prefix}_limit", numLabel, "Bound applied inside $scopeLabel.", numDefault, 5, 500, numUnit, scope = scopeLabel)
        sw("${prefix}_audit_timeline", "Log Runs to Timeline", "Records $scopeLabel runs in Activity Timeline.", def = true, scope = scopeLabel)
        sw("${prefix}_export_inc", "Include in Diagnostic Export", "Adds $scopeLabel summary to exported bundle.", def = false, scope = scopeLabel)
        sw("${prefix}_safe_guard", "Read-Only Safety Guard", "Prevents accidental mutation of user data in $scopeLabel.", def = true, scope = scopeLabel)
        if (actionKey != null && actionTitle != null && actionId != null) {
            act(actionKey, actionTitle, "Opens $scopeLabel.", actionId, scope = scopeLabel)
        }
    }

    b.cat("app_inspector", "App Inspector", DevCategoryGroup.INSPECTORS, "Inspect registered screens, modules, dependencies, and init status.", "App Insp") {
        toolSuite("app", "App Inspector", listOf(
            "show_screens" to "List Registered Screens — Lists Home, Flags, Tools, Profile, Settings, Dev.",
            "show_modules" to "List Feature Modules — Lists Comparator, Changelog, Merge, Converter.",
            "show_init_status" to "Show Module Init Status — Displays READY/LAZY/ACTIVE per module.",
            "show_dependencies" to "Show Internal Dependencies — Maps subsystem dependency links.",
            "show_availability" to "Show Feature Availability — Flags supported vs OS-restricted modules.",
            "show_manifest_info" to "Inspect Manifest Summary — Lists declared activity, provider, perms.",
            "show_build_config" to "Inspect BuildConfig Flags — Shows versionName 3.42.76 & code 34276.",
            "show_resource_stats" to "Show Resource Footprint — Counts XML drawables, strings, themes.",
            "show_data_stores" to "List Storage Locations — Shows Room DB, prefs, and isolated dev folder.",
            "show_memory_share" to "Show Approx Process Heap — Links real JVM heap alongside module list.",
            "show_sdk_targets" to "Show min/target/compile SDK — Displays 24 / 36 / 36 accurately.",
            "check_module_errors" to "Surface Module Error Counts — Shows error count per subsystem.",
            "show_pdf_subsystem" to "Inspect PDF Export Engine — Verifies native PdfDocument readiness.",
            "show_theme_subsystem" to "Inspect Theme Engine — Verifies active preset & custom fonts."
        ), listOf("All Modules", "Screens", "Storage"), "Max Listed", 60, "rows", "open_app_insp", "Open App Inspector", "open_app_inspector")
    }

    b.cat("search_analyzer", "Search Analyzer", DevCategoryGroup.INSPECTORS, "Analyze search indexing, query timing, ranking, and history stats.", "Search Diag") {
        toolSuite("sa", "Search Analyzer", listOf(
            "show_index_tokens" to "Show Inverted Token Count — Displays total unique indexed tokens.",
            "show_index_build_ms" to "Show Index Build Latency — Reports ms to construct search index.",
            "show_last_query_us" to "Show Last Query Timing (µs) — Displays exact execution microseconds.",
            "show_avg_query_us" to "Show Average Query Time — Tracks rolling mean across session queries.",
            "show_match_ranking" to "Inspect Ranking Scores — Explains why top hits ranked highest.",
            "show_zero_hit_queries" to "Track Zero-Result Queries — Helps spot missing search aliases.",
            "show_top_keywords" to "Show Frequent Keywords — Displays local top search terms.",
            "benchmark_10_queries" to "Run 10-Query Benchmark — Executes repeatable search speed test.",
            "check_alias_coverage" to "Audit Alias Coverage — Reports % of settings with synonyms.",
            "check_desc_index" to "Verify Description Indexing — Confirms full-text lookup active.",
            "check_id_lookup" to "Verify Exact ID Lookup — Tests dot-separated ID resolution.",
            "check_case_fold" to "Verify Case Folding — Confirms case-insensitive tokenization.",
            "show_index_mem_kb" to "Estimate Index Size (KB) — Reports rough memory footprint.",
            "allow_history_wipe" to "Allow Clearing Search Stats — Resets local query analytics cleanly."
        ), listOf("Live Stats", "Ranking", "Benchmark"), "Sample Queries", 25, "queries", "run_search_bench", "Run Search Benchmark", "benchmark_search")
    }

    b.cat("flag_sys_insp", "Flag System Inspector", DevCategoryGroup.INSPECTORS, "Audit active MetaConfig mapping integrity, codes, duplicates, and coverage.", "Flag Insp") {
        toolSuite("fsi", "Flag System Inspector", listOf(
            "check_total_counts" to "Show Universal & Sub Counts — Reads live active mapping totals.",
            "check_categories" to "Show Category Distribution — Ranks categories by flag density.",
            "check_dup_codes" to "Scan Duplicate Stable IDs — Detects colliding numeric codes.",
            "check_dup_names" to "Scan Duplicate Flag Names — Detects repeated universal names.",
            "check_unresolved" to "Detect Unresolved Codes — Flags blank or non-numeric codes.",
            "check_sub_relations" to "Validate Sub-Flag Parents — Checks parent-child linkage integrity.",
            "check_coverage_pct" to "Compute Coverage Percentage — Measures % entries with valid codes.",
            "check_cat_casing" to "Check Category Naming — Highlights inconsistent category casing.",
            "lookup_single_flag" to "Quick Flag Lookup Input — Lookup name/code in active mapping.",
            "compare_builtin_note" to "Compare Source Origin — Notes built-in vs custom imported mapping.",
            "show_db_cache_sync" to "Check Room Cache Parity — Compares live mapping vs cached DB rows.",
            "check_empty_parents" to "Count Empty Parent Flags — Reports flags with 0 sub-flags.",
            "check_special_chars" to "Check Malformed Names — Detects control chars or trim issues.",
            "redact_export_names" to "Anonymize Flag Names — Exports counts only without private names."
        ), listOf("Integrity", "Categories", "Lookup"), "Max Issues", 100, "issues", "open_flag_insp", "Open Flag System Inspector", "open_flag_inspector")
    }

    b.cat("backup_inspector", "Backup Inspector", DevCategoryGroup.INSPECTORS, "Inspect JSON trees, iBackup manifests, value types, and integrity.", "Backup Insp") {
        toolSuite("bi", "Backup Inspector", listOf(
            "tree_visualizer" to "JSON Tree Visualizer — Renders hierarchical key/value summary.",
            "manifest_inspector" to "iBackup Manifest Check — Validates header & version fields.",
            "value_type_stats" to "Value Type Breakdown — Counts bool, int, float, string tokens.",
            "metadata_check" to "Metadata Field Audit — Detects missing app/version/date fields.",
            "dup_entry_scan" to "Duplicate Entry Scanner — Finds repeated flag identifiers.",
            "size_analysis" to "Size Breakdown Report — Compares header vs payload bytes.",
            "integrity_sha256" to "Compute Integrity SHA-256 — Generates verifiable file hash.",
            "structure_compare" to "Structure Diff Summary — Highlights added/removed key paths.",
            "warn_corrupt_json" to "Flag Malformed Syntax — Reports exact line/column error.",
            "warn_unknown_types" to "Highlight Unknown Tokens — Notes unrecognized value types.",
            "redact_preview_vals" to "Mask Raw Values Option — Protects private config values.",
            "check_encoding_utf8" to "Verify UTF-8 Validity — Flags malformed text encoding.",
            "readonly_lock" to "Strictly Read-Only Mode — Never modifies source backup files.",
            "save_audit_note" to "Attach Audit Note — Links inspection summary to Dev Notes."
        ), listOf("Summary", "Tree", "Manifest"), "Preview Rows", 100, "rows", "open_backup_insp", "Open Backup Inspector", "open_backup_inspector")
    }

    b.cat("json_playground", "JSON Playground", DevCategoryGroup.TESTING, "Interactive formatter, minifier, validator, path lookup, and comparator.", "JSON Lab") {
        toolSuite("jp", "JSON Playground", listOf(
            "syntax_colors" to "Syntax Highlighting — Colorizes keys, strings, numbers, bools.",
            "pretty_format" to "Pretty-Print Formatter — Formats JSON with configurable indent.",
            "minify_mode" to "One-Line Minifier — Strips redundant whitespace cleanly.",
            "strict_validate" to "Strict RFC Validator — Reports exact syntax error location.",
            "tree_view" to "Structured Tree View — Shows nested object/array counts.",
            "path_lookup" to "Dot/Bracket Path Lookup — Queries values via `$.a.b[0]`.",
            "key_comparator" to "Two-JSON Key Compare — Highlights added/removed/changed keys.",
            "schema_check" to "Basic Schema Validator — Checks required keys & expected types.",
            "safe_samples" to "Load Safe Sample Fixtures — Built-in sample MetaTools payloads.",
            "dup_key_detect" to "Detect Duplicate Keys — Flags repeated object keys.",
            "show_byte_count" to "Show Input/Output Bytes — Displays compression savings.",
            "show_timing_us" to "Show Parse Timing (µs) — Measures JSON engine speed.",
            "copy_output" to "One-Tap Copy Result — Copies via SafeClipboardHelper.",
            "clear_confirm" to "Confirm Clearing Input — Prevents wiping large scratch JSON."
        ), listOf("Format", "Minify", "Tree", "Path", "Compare"), "Indent Spaces", 2, "sp", "launch_json_lab", "Open JSON Playground", "open_json_playground")
    }

    b.cat("file_sys_insp", "File System Inspector", DevCategoryGroup.INSPECTORS, "Safely browse app-accessible directories without bypassing Android sandbox.", "File Insp") {
        toolSuite("fs", "File System Inspector", listOf(
            "browse_files_dir" to "Browse filesDir — Lists app-private persistent folders.",
            "browse_cache_dir" to "Browse cacheDir — Lists temporary and share cache folders.",
            "browse_ext_cache" to "Browse externalCacheDir — Lists external app cache if mounted.",
            "browse_dev_folder" to "Browse developer_options/ — Shows isolated dev config files.",
            "show_file_meta" to "Show Size & Timestamp — Displays bytes and modified date.",
            "show_file_type" to "Show Detected Extension — Labels JSON, TXT, PDF, DB, BIN.",
            "show_tmp_files" to "Highlight Temp Artifacts — Flags `.tmp` and stale share files.",
            "show_export_locs" to "Show Export Folder Summary — Lists SAF/FileProvider directories.",
            "sort_by_size" to "Default Sort Largest First — Surfaces biggest space consumers.",
            "block_root_access" to "Respect Sandbox Boundary — Never probes protected `/data` or `/system`.",
            "preview_small_text" to "Read-Only Text Preview — Previews small JSON/TXT safely (<64KB).",
            "confirm_temp_del" to "Confirm Before Deletion — Only permits removing safe temp files.",
            "show_total_bytes" to "Display Directory Totals — Sums recursive byte totals.",
            "redact_abs_paths" to "Shorten Sandbox Prefixes — Displays clean relative paths."
        ), listOf("filesDir", "cacheDir", "dev_options"), "List Cap", 150, "files", "launch_fs_insp", "Open File System Inspector", "open_file_inspector")
    }

    b.cat("db_inspector", "Database Inspector", DevCategoryGroup.INSPECTORS, "Inspect Room `metatools_cache.db` tables, row counts, schema, and integrity.", "DB Insp") {
        toolSuite("dbi", "Database Inspector", listOf(
            "count_mapping_sources" to "Count mapping_sources — Live row count query.",
            "count_mapping_cats" to "Count mapping_categories — Live row count query.",
            "count_cached_flags" to "Count cached_universal_flags — Live row count query.",
            "count_op_history" to "Count operation_history — Live row count query.",
            "count_tool_prefs" to "Count tool_preferences — Live row count query.",
            "count_file_cache" to "Count file_cache_metadata — Live row count query.",
            "inspect_table_schema" to "Run PRAGMA table_info — Displays column names & SQL types.",
            "inspect_indexes" to "Run PRAGMA index_list — Displays index diagnostics.",
            "run_quick_check" to "Run PRAGMA quick_check — Verifies SQLite page integrity.",
            "show_db_bytes" to "Show DB/WAL/SHM Sizes — Reports exact disk footprint.",
            "readonly_browse" to "Read-Only Sample Rows — Previews top N rows safely.",
            "measure_query_ms" to "Measure Query Latency (ms) — Shows elapsed time per PRAGMA.",
            "show_user_version" to "Show SQLite Schema Version — Displays Room DB version.",
            "protect_data" to "Never Drop User Tables — Strictly inspection-only access."
        ), listOf("Tables", "Schema", "Integrity"), "Row Preview", 25, "rows", "launch_db_insp", "Open Database Inspector", "open_db_inspector")
    }

    b.cat("cache_inspector", "Cache Inspector", DevCategoryGroup.INSPECTORS, "Analyze cache categories, stale artifacts, expiration, and selective cleanup.", "Cache Insp") {
        toolSuite("ci", "Cache Inspector", listOf(
            "cat_shared_exports" to "Track shared_exports/ — Temporary PDF/TXT share artifacts.",
            "cat_temp_uploads" to "Track Temporary Work Files — Leftover `.tmp` write buffers.",
            "cat_theme_cache" to "Track Theme Preview Cache — Separates regenerable cache only.",
            "cat_other_cache" to "Track Misc Cache Files — Catch-all for other cacheDir files.",
            "show_age_hours" to "Show File Age (Hours) — Calculates age against expiration TTL.",
            "recommend_cleanup" to "Show Cleanup Advisory — Suggests clearing expired files.",
            "selective_delete" to "Allow Per-Category Clear — Clears selected category only.",
            "protect_recent" to "Protect Active Share Files — Skips files <10 minutes old.",
            "protect_fonts_photos" to "Never Touch User Assets — Protects custom fonts & wallpapers.",
            "show_reclaimed_bytes" to "Show Reclaimed Total — Reports exact freed bytes after clear.",
            "rebuild_search_idx" to "Rebuild Dev Search Index — Re-indexes catalog cleanly.",
            "dry_run_preview" to "Show Dry-Run Savings — Previews bytes before deletion.",
            "show_empty_dirs" to "Clean Empty Folders — Removes empty subfolders post-clear.",
            "refresh_after_clear" to "Re-Scan Immediately — Updates bars right after cleanup."
        ), listOf("Breakdown", "Expired", "Dry Run"), "TTL Hours", 24, "hrs", "launch_cache_insp", "Open Cache Inspector", "open_cache_inspector")
    }

    b.cat("task_manager", "Advanced Task Manager", DevCategoryGroup.DIAGNOSTICS, "Monitor active app-managed jobs, coroutines, durations, and failures.", "Task Mgr") {
        toolSuite("tm", "Task Manager", listOf(
            "show_active_jobs" to "List Active Managed Jobs — Reads PerformanceDiagnosticsManager.",
            "show_completed_jobs" to "List Recent Stage Timings — Shows duration & success status.",
            "show_failed_jobs" to "Highlight Failed Operations — Links failures directly to Error Center.",
            "show_thread_summary" to "Show JVM Thread Count — Displays active thread count live.",
            "show_memory_delta" to "Show Job Memory Delta — Displays heap delta per completed job.",
            "allow_cancel_job" to "Expose Safe Cancel Button — Cancels cancellable active jobs.",
            "show_job_progress" to "Show Item Progress Bars — Shows processed/total counters.",
            "show_uptime_elapsed" to "Show Elapsed Run Duration — Displays running job age in ms/s.",
            "show_coroutine_note" to "Show Coroutine Scope Info — Reports Dispatchers pool health.",
            "auto_poll_while_open" to "Live Refresh When Visible — Updates active jobs every 1.5s.",
            "pause_poll_closed" to "Stop Polling When Hidden — Zero overhead outside Task Manager.",
            "warn_slow_5s" to "Flag Slow Tasks >5s — Amber badge on long-running jobs.",
            "filter_failed_only" to "Toggle Failed-Only Filter — Quickly isolate problem tasks.",
            "clear_completed_hist" to "Allow Clearing History — Clears completed display log only."
        ), listOf("Active", "History", "Failures"), "History Cap", 40, "jobs", "launch_task_mgr", "Open Task Manager", "open_task_manager")
    }

    b.cat("network_center", "Network Diagnostics Center", DevCategoryGroup.DIAGNOSTICS, "Connectivity state, DNS check, manifest permission honesty, and history.", "Net Center") {
        toolSuite("nc", "Network Center", listOf(
            "read_net_state" to "Read Active Network State — Queries ConnectivityManager safely.",
            "check_perm_status" to "Show INTERNET / NET_STATE — Reports manifest declarations honestly.",
            "run_local_dns_test" to "Test Localhost Resolution — Safe local DNS resolution timing.",
            "show_offline_ready" to "Confirm Offline Usability — Verifies MetaTools works offline.",
            "show_retry_summary" to "Show Retry Diagnostics — Tracks retries in API Playground.",
            "show_probe_history" to "Show Probe History Log — Lists recent status & timing checks.",
            "privacy_mask_hosts" to "Mask Hostnames in Export — Protects endpoints in shared reports.",
            "block_bg_polling" to "Zero Automatic Bg Pings — Only checks when user initiates.",
            "warn_no_permission" to "Clear Permission Warning — Explains when OS denies state query.",
            "show_latency_bars" to "Show Timing Bar Sparkline — Visualizes recent check durations.",
            "safe_tls_note" to "Note TLS/HTTPS Best Practice — Advises encrypted probes only.",
            "allow_history_clear" to "Allow Clearing Probe Log — Wipes session network history.",
            "include_dns_ms" to "Show DNS Duration (ms) — Reports lookup timing cleanly.",
            "mock_offline_check" to "Test Offline Fallback Path — Verifies clean offline error copy."
        ), listOf("Status", "DNS", "History"), "Timeout (s)", 8, "sec", "launch_net_ctr", "Open Network Center", "open_network_center")
    }

    b.cat("api_playground", "API Testing Playground", DevCategoryGroup.TESTING, "Test local mock responses and safe authorized requests without exposing secrets.", "API Lab") {
        toolSuite("ap", "API Playground", listOf(
            "local_mock_engine" to "Enable Local Mock Responder — Returns safe synthetic JSON responses.",
            "custom_status_sim" to "Simulate HTTP Status Codes — Preview 200, 400, 404, 500 handling.",
            "inspect_headers" to "Inspect Sanitized Headers — Displays safe headers with secrets masked.",
            "pretty_json_body" to "Format JSON Response Body — Pretty-prints structured payloads.",
            "measure_elapsed_ms" to "Measure Request Duration — Displays round-trip timing cleanly.",
            "request_history" to "Retain Recent Test History — Re-run previous mock requests.",
            "redact_auth" to "Auto-Redact Auth Headers — Masks Bearer/Cookie/Token values.",
            "no_secret_access" to "Block Private Credentials — Never exposes BuildConfig API keys.",
            "no_auth_bypass" to "No Auth Bypass Controls — Keeps all safety checks intact.",
            "copy_sanitized_res" to "Copy Sanitized Response — Safe clipboard output helper.",
            "mock_latency_sim" to "Simulate Network Latency — Adds optional delay for timeout testing.",
            "test_malformed_json" to "Simulate Bad JSON Body — Verifies graceful parser recovery.",
            "test_empty_body" to "Simulate 204 Empty Response — Checks empty-state handling.",
            "clear_req_history" to "Clear Request History — Removes saved playground requests."
        ), listOf("Mock 200", "Mock 404", "Mock 500", "Timeout"), "Mock Delay", 150, "ms", "launch_api_lab", "Open API Playground", "open_api_playground")
    }

    b.cat("notif_center", "Notification Testing Center", DevCategoryGroup.TESTING, "Send local test notifications, inspect channels, and check OS permissions.", "Notif Lab") {
        toolSuite("ntc", "Notification Center", listOf(
            "check_os_enabled" to "Check OS Notification State — Reads live enabled/blocked switch.",
            "check_post_perm" to "Check POST_NOTIFICATIONS — Android 13+ runtime status check.",
            "list_channels" to "List Registered Channels — Shows ID, name, and importance.",
            "send_low_test" to "Preview Low Importance — Sends quiet low-priority test.",
            "send_default_test" to "Preview Default Importance — Sends standard test alert.",
            "send_high_test" to "Preview High Importance — Sends heads-up priority test.",
            "preview_in_app" to "In-App Banner Preview — Works even if OS blocks notifications.",
            "auto_group_alerts" to "Group Test Alerts — Keeps notification shade tidy.",
            "show_timestamp" to "Append Timestamp to Body — Distinguishes rapid test alerts.",
            "silent_default" to "Mute Sound by Default — Friendly quiet testing mode.",
            "respect_dnd_mode" to "Respect System DND — Never overrides Do Not Disturb.",
            "link_notif_settings" to "Open System Notif Settings — Deep link to Android settings.",
            "rate_limit_burst" to "Rate-Limit Rapid Sends — Prevents accidental alert flood.",
            "log_send_status" to "Log Test Delivery Result — Records sent/blocked in Timeline."
        ), listOf("Default", "Low", "High", "In-App"), "Max Burst", 5, "alerts", "launch_notif_ctr", "Open Notification Center", "open_notif_center")
    }

    b.cat("perm_inspector", "Permission Inspector", DevCategoryGroup.INSPECTORS, "Audit granted, denied, and restricted Android permissions honestly.", "Perm Insp") {
        toolSuite("pi", "Permission Inspector", listOf(
            "show_granted" to "List Granted Permissions — Reads live PackageManager state.",
            "show_denied" to "List Denied Permissions — Highlights actionable denied perms.",
            "show_not_declared" to "List Unrequested Caps — Confirms broad perms are NOT declared.",
            "show_restricted" to "List System-Only Caps — Explains root/system restrictions clearly.",
            "show_explanations" to "Plain-Language Purposes — Explains why each perm exists.",
            "show_protection" to "Show Protection Levels — Normal, Dangerous, or Signature.",
            "check_storage_clean" to "Audit Scoped Storage — Verifies zero broad media perms.",
            "check_overlay" to "Audit Overlay Capability — Read-only status display.",
            "check_battery_opt" to "Audit Doze Exemption — Read-only battery optimization check.",
            "check_notifications" to "Audit Notification Access — Reads current OS switch state.",
            "deep_link_settings" to "Open App Info Settings — Safe ACTION_APPLICATION_DETAILS link.",
            "refresh_on_return" to "Auto-Refresh on Resume — Updates status right after Settings.",
            "export_perm_audit" to "Include Audit in Report — Appends anonymous grant counts.",
            "verify_least_priv" to "Least-Privilege Pass Badge — Confirms Play policy alignment."
        ), listOf("All", "Granted", "Denied", "Not Declared"), "Max Shown", 40, "perms", "launch_perm_insp", "Open Permission Inspector", "open_perm_inspector")
    }

    b.cat("compat_lab", "Device Compatibility Lab", DevCategoryGroup.INSPECTORS, "API matrix, hardware features, memory class, display modes, and warnings.", "Compat Lab") {
        toolSuite("clab", "Compatibility Lab", listOf(
            "check_api_matrix" to "API Level Matrix — Compares device SDK vs MetaTools features.",
            "check_memory_class" to "Memory Class Tier — Shows RAM MB and largeHeap class.",
            "check_cpu_abis" to "CPU ABI Support — Lists 64-bit / 32-bit ABIs.",
            "check_display_modes" to "Supported Display Modes — Enumerates real Hz/resolution modes.",
            "check_hdr_gamut" to "HDR & Wide Color Gamut — Displays real screen capabilities.",
            "check_locale_info" to "Locale & RTL Status — Displays BCP-47 list and direction.",
            "check_hw_touch" to "Touchscreen & Multitouch — Checks PackageManager feature flags.",
            "check_vulkan_note" to "Graphics Feature Check — Notes declared GLES version.",
            "check_keystore" to "Keystore Availability Note — Reports AndroidKeyStore status.",
            "check_fileprovider" to "FileProvider Health — Confirms content:// sharing ready.",
            "check_pdf_native" to "Native PdfDocument Ready — Confirms vector PDF export support.",
            "check_saf_intents" to "SAF Picker Intent Check — Verifies document picker availability.",
            "show_compat_warns" to "Surface OS Warnings — Flags unsupported API-gated settings.",
            "copy_compat_report" to "Copy Compatibility Matrix — Clean sanitized clipboard export."
        ), listOf("Summary", "Features", "Display Modes"), "Min API Check", 24, "api", "launch_compat_lab", "Open Compatibility Lab", "open_compat_lab")
    }

    b.cat("anim_playground", "Animation Playground", DevCategoryGroup.TESTING, "Preview durations, interpolators, transitions, and motion pacing live.", "Anim Lab") {
        toolSuite("anp", "Animation Playground", listOf(
            "preview_fade" to "Fade Transition Test — Live alpha transition card.",
            "preview_slide" to "Slide Transition Test — Horizontal/vertical offset card.",
            "preview_scale" to "Scale Spring Test — Subtle zoom-in/out spring box.",
            "preview_expand" to "Accordion Expand Test — Simulates category card expansion.",
            "compare_curves" to "Side-by-Side Curve Race — Compares Linear vs FastOutSlowIn vs Spring.",
            "custom_duration" to "Adjustable Duration Slider — Test 50ms to 1500ms live.",
            "repeat_loop" to "Loop Preview Toggle — Repeats motion continuously while open.",
            "respect_reduce_motion" to "Test Reduce Motion Override — Verifies instant snap fallback.",
            "show_frame_pacing" to "Show Frame Budget Counter — Displays 16.6ms / 8.3ms reference.",
            "show_curve_formula" to "Display Easing Description — Explains curve feel & use case.",
            "sync_global_scale" to "Test Global Anim Scale — Previews `animations.duration_scale`.",
            "reset_anim_defaults" to "Quick Reset Playground — Restores 300ms FastOutSlowIn.",
            "stop_on_background" to "Pause Loop on Hidden — Saves battery when tab changes.",
            "save_favorite_curve" to "Note Preferred Curve — Logs favorite curve to Dev Notes."
        ), listOf("FastOutSlowIn", "Linear", "Spring", "Decelerate", "Overshoot"), "Duration (ms)", 300, "ms", "launch_anim_lab", "Open Animation Playground", "open_anim_playground")
    }

    b.cat("gesture_playground", "Gesture Testing Playground", DevCategoryGroup.TESTING, "Test tap, double-tap, long-press, swipe, drag, and scroll recognition.", "Gesture Lab") {
        toolSuite("gp", "Gesture Playground", listOf(
            "detect_tap" to "Single Tap Detection — Records tap timestamp & X/Y position.",
            "detect_double_tap" to "Double-Tap Detection — Measures gap ms between taps.",
            "detect_long_press" to "Long-Press Calibration — Tests current Home trigger duration.",
            "detect_swipe" to "Swipe Direction & Velocity — Reports Up/Down/Left/Right velocity.",
            "detect_drag" to "Drag Offset Tracker — Displays live delta X/Y distance.",
            "detect_scroll_cancel" to "Scroll-Cancel Guard Test — Verifies scrolling cancels long-press.",
            "show_touch_slop" to "Show Device Touch Slop — Reads ViewConfiguration.scaledTouchSlop.",
            "show_pointer_count" to "Show Active Pointer Count — Detects multi-touch reliably.",
            "show_event_log" to "Live Gesture Event Log — Lists last 15 recognized gestures.",
            "apply_duration_home" to "Sync Duration to Home — Copies tested hold ms to Home trigger.",
            "haptic_test_btn" to "Test Haptic Pulse — Verifies tactile activation feel.",
            "show_latency_ms" to "Show Press-to-Trigger ms — Measures exact hold recognition.",
            "configurable_area" to "Adjustable Test Pad Size — Tests narrow vs full-width hit zones.",
            "clear_gesture_log" to "Clear Event Log — Resets gesture test history cleanly."
        ), listOf("All Gestures", "Long-Press Only", "Swipe/Drag"), "Pad Height", 200, "dp", "launch_gesture_lab", "Open Gesture Playground", "open_gesture_playground")
    }

    b.cat("theme_studio", "Advanced Theme Studio", DevCategoryGroup.UI_UX, "Theme snapshots, component previews, color tokens, and theme comparison.", "Theme Studio") {
        toolSuite("ts", "Theme Studio", listOf(
            "snapshot_current" to "Save Theme Snapshot — Captures active MetaTools colors locally.",
            "compare_snapshots" to "Compare Two Snapshots — Highlights hex & spacing differences.",
            "preview_button_set" to "Preview Button Tokens — Shows Primary, Secondary, Pill states.",
            "preview_card_set" to "Preview Card Tokens — Shows AMOLED & elevated card pairings.",
            "preview_status_set" to "Preview Status Palette — Shows Success/Warning/Error/Info.",
            "preview_input_set" to "Preview Input Tokens — Shows focused & unfocused fields.",
            "preview_typo_set" to "Preview Typography Presets — Shows heading/body/mono hierarchy.",
            "preview_spacing_set" to "Preview Spacing Presets — Shows Compact/Standard/Expanded.",
            "preview_icons_set" to "Preview Icon Tint Grid — Shows supplied XML icons on theme.",
            "export_theme_tokens" to "Export Token JSON — Writes portable theme token snapshot.",
            "import_theme_check" to "Validate Token Import — Checks ARGB hex formatting safely.",
            "audit_wcag_live" to "Live WCAG Status Badge — Flags low-contrast token combos.",
            "link_main_theme" to "Keep Main App Unchanged — Previews locally unless applied.",
            "reset_studio_draft" to "Reset Preview Draft — Reverts unsaved studio preview."
        ), listOf("Tokens", "Components", "Compare"), "Preview Count", 12, "items")
    }

    b.cat("design_sys_insp", "Design System Inspector", DevCategoryGroup.INSPECTORS, "Audit buttons, cards, inputs, labels, icons, dialogs, and spacing tokens.", "Design Sys") {
        toolSuite("dsi", "Design System", listOf(
            "audit_buttons" to "Audit Button System — Verifies heights, corners, contrast.",
            "audit_cards" to "Audit Card System — Verifies borders, radii, elevation.",
            "audit_labels" to "Audit Label System — Checks uppercase headers & body scale.",
            "audit_inputs" to "Audit Input System — Checks rounded search & text fields.",
            "audit_icons" to "Audit Icon System — Checks XML vector consistency & labels.",
            "audit_dialogs" to "Audit Dialog System — Checks modals, scrims, action order.",
            "audit_navigation" to "Audit Navigation System — Confirms clean 4-tab bottom bar.",
            "audit_spacing" to "Audit Spacing Scale — Confirms 8dp grid discipline.",
            "audit_typography" to "Audit Type Scale — Checks readable sp minimums & mono.",
            "audit_color_tokens" to "Audit Color Tokens — Confirms zero hardcoded neon slop.",
            "audit_accessibility" to "Audit A11y Baseline — Verifies 48dp targets & TalkBack.",
            "audit_empty_errors" to "Audit Empty/Error States — Checks clear recovery guidance.",
            "generate_scorecard" to "Compute Design Score % — Summarizes consistency checklist.",
            "export_scorecard" to "Export Consistency Report — Writes clean text checklist."
        ), listOf("Scorecard", "Issues", "Tokens"), "Pass Target", 95, "%")
    }

    b.cat("dep_viewer", "Configuration Dependency Viewer", DevCategoryGroup.WORKSPACE, "Inspect parent→child dependencies and incompatible setting warnings.", "Deps Viewer") {
        toolSuite("dv", "Dependency Viewer", listOf(
            "list_all_deps" to "List All Setting Dependencies — Shows parent → child links.",
            "show_unsatisfied" to "Highlight Unsatisfied Links — Shows inactive dependent rows.",
            "detect_cycles" to "Check Circular Dependencies — Verifies DAG acyclicity.",
            "detect_missing_parent" to "Check Missing Parent IDs — Verifies every ref exists in catalog.",
            "show_impact_preview" to "Preview Disable Impact — Lists children affected by turning off.",
            "show_api_deps" to "Show API-Level Gates — Lists Android version prerequisites.",
            "show_perm_deps" to "Show Permission Gates — Lists runtime permission links.",
            "prevent_invalid_state" to "Block Invalid Combinations — Guards conflicting options.",
            "group_by_parent" to "Group Children by Parent — Tree-style dependency view.",
            "search_dep_graph" to "Filter Dependency Links — Lookup by setting ID.",
            "verify_safe_mode_deps" to "Audit Safe Mode Overrides — Lists flags overridden in Safe Mode.",
            "verify_exp_deps" to "Audit Experimental Gate — Lists settings requiring Exp mode.",
            "export_dep_graph" to "Export Dependency List — Plain text graph summary.",
            "auto_fix_hint" to "Suggest Enabling Parent — Shows one-tap fix hint."
        ), listOf("All Links", "Active", "Blocked"), "Max Edges", 100, "links")
    }

    b.cat("preset_mgr", "Advanced Settings Preset Manager", DevCategoryGroup.WORKSPACE, "Create, duplicate, compare, import/export, and restore developer profiles.", "Presets") {
        toolSuite("pm", "Preset Manager", listOf(
            "create_profile" to "Save Current as Profile — Snapshots all modified settings.",
            "duplicate_profile" to "Duplicate Existing Profile — Clones profile for experimentation.",
            "rename_profile" to "Rename Saved Profile — Updates profile display label.",
            "delete_profile" to "Delete Profile (Confirm) — Prompts confirmation before removal.",
            "compare_profiles" to "Compare Two Profiles — Opens diff view between presets.",
            "export_profile_json" to "Export Profile as JSON — Shares single preset cleanly.",
            "import_profile_json" to "Import Profile JSON — Validates & loads external preset.",
            "one_click_restore" to "One-Click Apply Preset — Safely snapshots current before apply.",
            "builtin_perf_preset" to "Built-In: Performance Mode — Minimal motion, fast debounce.",
            "builtin_diag_preset" to "Built-In: Deep Diagnostics — Debug logs & timing badges on.",
            "builtin_safe_preset" to "Built-In: Minimal Safe — Factory defaults, zero experiments.",
            "lifecycle_trigger_note" to "Trigger Event Tag — Labels Manual / Session / Safe presets.",
            "validate_before_apply" to "Pre-Validate Preset Keys — Skips unsupported API keys.",
            "keep_on_reset" to "Protect Profiles on Reset — Optional keep-profiles toggle."
        ), listOf("Manual", "Built-In", "Compare"), "Max Profiles", 25, "profiles", "open_profiles", "Open Profile & Preset Manager", "open_config_profiles")
    }

    b.cat("diff_viewer", "Configuration Diff Viewer", DevCategoryGroup.WORKSPACE, "Compare current config vs defaults, profiles, snapshots, or imported files.", "Diff Viewer") {
        toolSuite("dfv", "Diff Viewer", listOf(
            "diff_vs_defaults" to "Compare vs Factory Defaults — Highlights every modified option.",
            "diff_vs_snapshot" to "Compare vs Snapshot — Compares against saved recovery point.",
            "diff_vs_profile" to "Compare vs Saved Profile — Checks drift from preset.",
            "diff_vs_imported" to "Compare vs Imported File — Previews changes before apply.",
            "show_added_only" to "Show Added Keys — Filters newly introduced keys.",
            "show_removed_only" to "Show Removed Keys — Filters keys absent in target.",
            "show_modified_only" to "Show Modified Keys — Filters changed values only.",
            "show_unchanged" to "Include Unchanged Keys — Toggle full baseline listing.",
            "show_diff_counts" to "Show + / - / ~ Counters — Instant summary badge at top.",
            "copy_diff_text" to "Copy Readable Diff Report — Safe clipboard text diff.",
            "export_diff_json" to "Export Diff Summary JSON — Structured delta report.",
            "highlight_risky_diff" to "Highlight Risky Deltas — Marks risky or restart-required edits.",
            "revert_single_diff" to "Revert Single Diff Row — Restores baseline value directly.",
            "sort_diff_by_cat" to "Group Diff by Category — Organizes deltas logically."
        ), listOf("vs Defaults", "vs Snapshot", "vs Profile"), "Max Rows", 200, "rows", "open_diff_viewer", "Open Configuration Diff Viewer", "open_config_diff")
    }

    b.cat("activity_timeline", "Developer Activity Timeline", DevCategoryGroup.DIAGNOSTICS, "Timestamped audit log of setting edits, imports, resets, diagnostics, tests.", "Timeline") {
        toolSuite("at", "Activity Timeline", listOf(
            "track_settings" to "Track Setting Edits — Logs old→new transitions.",
            "track_imports" to "Track Config Imports — Logs imported key counts.",
            "track_exports" to "Track Config Exports — Logs format and scope exported.",
            "track_resets" to "Track Reset Operations — Logs individual, category, and full resets.",
            "track_diagnostics" to "Track Diagnostics Runs — Logs health checks & audits.",
            "track_tests" to "Track Automated Test Runs — Logs pass/fail test summaries.",
            "track_console" to "Track Console Commands — Logs executed command verbs.",
            "track_security" to "Track Lock/PIN Events — Logs access lock changes.",
            "filter_by_kind" to "Filter Timeline by Event Kind — Quick pill filtering.",
            "show_rel_time" to "Show Relative Timestamps — Displays '2m ago' alongside HH:mm.",
            "persist_timeline" to "Persist Timeline Across Runs — Stored inside isolated dev folder.",
            "export_timeline" to "Export Timeline Report — Privacy-safe export text.",
            "clear_timeline" to "Allow Clearing Timeline — Confirm-guarded log wipe.",
            "group_by_day" to "Group Events by Date — Clean daily separators."
        ), listOf("All Events", "Edits", "Resets", "Tests"), "Max Events", 300, "events")
    }

    b.cat("error_center", "Advanced Error Center", DevCategoryGroup.DIAGNOSTICS, "Group duplicate exceptions, inspect stack summaries, and export safely.", "Error Ctr") {
        toolSuite("ec", "Error Center", listOf(
            "group_duplicates" to "Collapse Duplicate Errors — Aggregates repeat counts cleanly.",
            "show_frequency" to "Show Occurrence Counts — Displays hit badge per error group.",
            "show_module_tag" to "Show Affected Module — Identifies owning subsystem.",
            "show_short_stack" to "Show Top Stack Summary — Concise 6-frame summary where present.",
            "mark_acknowledged" to "Allow Dismissing Errors — Marks handled entries resolved.",
            "merge_perf_errors" to "Include Performance Manager — Shows tool errors alongside dev errors.",
            "filter_unacked" to "Filter Unresolved Only — Focuses on active warnings.",
            "show_first_last_seen" to "Show First/Last Seen Times — Reveals recurring issues.",
            "redact_export" to "Redact Paths on Export — Masks device paths before sharing.",
            "warn_repeat_spike" to "Flag High-Frequency Spikes — Alerts when count >= 5.",
            "no_auto_upload" to "Strictly Local Error Store — Never leaves device without share.",
            "copy_error_summary" to "Copy Error Summary — Quick safe clipboard copy.",
            "clear_resolved" to "Clear Resolved Only — Keeps active errors visible.",
            "export_error_report" to "Export Error Report — Generates redacted text report."
        ), listOf("Active", "Grouped", "All"), "Max Groups", 80, "errors", "launch_err_ctr", "Open Advanced Error Center", "open_error_center")
    }

    b.cat("crash_prevention", "Crash Prevention Center", DevCategoryGroup.SECURITY, "Pre-flight safety checks, incompatible combo guard, and rollback.", "Crash Guard") {
        toolSuite("cp", "Crash Prevention", listOf(
            "validate_risky" to "Guard Risky Setting Changes — Shows clear impact warning.",
            "validate_deps" to "Check Active Dependencies — Prevents orphaned invalid states.",
            "validate_unsupported" to "Block Unsupported Actions — Stops unsupported OS calls safely.",
            "validate_disk_space" to "Check Disk Before Writes — Prevents truncated JSON writes.",
            "validate_json_size" to "Guard Huge JSON Inputs — Protects against OOM parsing.",
            "auto_last_good" to "Keep Last-Known-Good Point — Auto-updates on clean save.",
            "one_tap_rollback" to "Enable Instant Rollback — Restores verified snapshot fast.",
            "check_safe_mode_boot" to "Safe Mode Recovery Check — Offers recovery on repeat crash.",
            "highlight_risk_score" to "Show Config Risk Rating — Low/Moderate/High risk meter.",
            "list_risky_enabled" to "List Active Risky Flags — One-tap turn-off list.",
            "list_exp_enabled" to "List Active Experimental — Quick audit of lab flags.",
            "simulate_boot_check" to "Run Boot Safety Dry-Run — Verifies config parses cleanly.",
            "preserve_user_data" to "Guarantee Backup Safety — Never deletes user files.",
            "log_prevention_hit" to "Log Blocked Bad Changes — Tracks prevented mistakes."
        ), listOf("Balanced", "Strict", "Advisory"), "Risk Alert", 3, "flags", "launch_cp", "Open Crash Prevention Center", "open_crash_center")
    }

    b.cat("recovery_safe", "Recovery & Safe Mode", DevCategoryGroup.SECURITY, "Launch Developer Options safely without risking user settings or backups.", "Recovery") {
        toolSuite("rsm", "Recovery & Safe Mode", listOf(
            "safe_mode_toggle" to "Safe Mode Override Active — Temporarily disables experimental UI.",
            "preserve_settings" to "Keep Saved Settings Intact — Safe Mode bypasses without deleting.",
            "preserve_backups" to "Keep Backups Untouched — Never accesses user backup folder.",
            "preserve_mappings" to "Keep Mappings Untouched — Never modifies mapping JSON files.",
            "show_banner" to "Show Prominent Safe Banner — Clear indicator when Safe Mode active.",
            "auto_offer_on_corrupt" to "Recover Corrupt JSON — Falls back to defaults with backup copy.",
            "keep_corrupt_copy" to "Archive Corrupt File Copy — Saves `.corrupt` for inspection.",
            "list_snapshots" to "Browse Recovery Snapshots — Restores previous valid states.",
            "verify_checksum" to "Verify Snapshot SHA-256 — Rejects tampered snapshots.",
            "exit_safe_confirm" to "Confirm Exiting Safe Mode — Reminds user experiments resume.",
            "quick_disable_exp" to "Quick Disable Experiments — Resets experimental flags only.",
            "quick_restore_good" to "Restore Last-Known-Good — Reverts to last verified snapshot.",
            "recovery_console" to "Allow Recovery Console — Keeps `help`/`reset`/`status` working.",
            "log_recovery_event" to "Audit All Recovery Events — Records timestamps permanently."
        ), listOf("Normal", "Safe Mode", "Recovery"), "Snapshots", 10, "snaps")
    }

    b.cat("feature_matrix", "Feature Compatibility Matrix", DevCategoryGroup.INSPECTORS, "Matrix showing feature support by app version, Android API, and device.", "Feat Matrix") {
        toolSuite("fm", "Feature Matrix", listOf(
            "col_app_ver" to "Show App Version Support — MetaTools v3.42.76 alignment.",
            "col_min_api" to "Show Min Android API — Displays exact API requirement.",
            "col_device_ok" to "Show Current Device Status — Pass / Restricted / Unsupported.",
            "col_permission" to "Show Required Permission — Notes None vs Runtime perm.",
            "row_pdf_export" to "Row: PDF Export & Editor — Verifies native PdfDocument API.",
            "row_gg_template" to "Row: GG Template (T2) — Confirms registry availability.",
            "row_backup_merge" to "Row: Backup Merge Tool — Confirms multi-file merge ready.",
            "row_flags_studio" to "Row: Flags Studio — Confirms explorer engine status.",
            "row_dev_console" to "Row: Developer Console — Confirms internal CLI ready.",
            "row_notif_test" to "Row: Notification Tester — Checks Android 13+ permission.",
            "row_dynamic_color" to "Row: Dynamic Color — Checks Android 12+ support.",
            "row_thermal_api" to "Row: Thermal Monitor — Checks Android 10+ support.",
            "filter_unsupported" to "Filter Unsupported Only — Quickly spot device limits.",
            "export_matrix_txt" to "Export Matrix Summary — Writes clean compatibility table."
        ), listOf("All Features", "Supported", "Limited"), "Min API Filter", 24, "api")
    }

    b.cat("exp_registry", "Experimental Feature Registry", DevCategoryGroup.WORKSPACE, "Track feature IDs, release status, test status, dependencies, and rollback.", "Exp Registry") {
        toolSuite("er", "Experimental Registry", listOf(
            "show_feature_id" to "Show Unique Feature ID — Displays technical dotted key.",
            "show_release_stage" to "Show Release Stage — Alpha / Beta / Lab badge.",
            "show_test_status" to "Show Test Coverage Badge — Tested / Preview / Device-Dependent.",
            "show_dependencies" to "Show Prerequisite Flags — Lists parent gate dependencies.",
            "show_rollback_btn" to "One-Tap Feature Rollback — Reverts single experiment cleanly.",
            "require_master_gate" to "Require Experimental Gate — Honors safe experimental mode.",
            "confirm_activation" to "Confirm Enabling Experiment — Dialog warning before activating.",
            "track_toggle_history" to "Record Previous Toggle State — Links to Toggle History.",
            "filter_active_only" to "Filter Active Experiments — Quickly review enabled labs.",
            "filter_risky_only" to "Filter Risky Experiments — Highlights higher-risk flags.",
            "show_effect_note" to "Show Exact Effect Scope — Explains impacted screen/module.",
            "export_exp_list" to "Export Active Experiments — Compact list of enabled flags.",
            "batch_disable_all" to "Safe Disable-All Button — Turns off every lab flag at once.",
            "safe_mode_auto_off" to "Bypass in Safe Mode — Auto-disabled during recovery."
        ), listOf("All Lab Flags", "Enabled Only", "Risky Only"), "Max Shown", 100, "flags")
    }

    b.cat("toggle_history", "Feature Toggle History", DevCategoryGroup.DIAGNOSTICS, "Chronological history of setting toggles with one-tap restore.", "Toggle Hist") {
        toolSuite("th", "Toggle History", listOf(
            "record_old_value" to "Store Prior Value — Captures value immediately before edit.",
            "record_new_value" to "Store New Value — Captures applied setting token.",
            "record_source" to "Tag Edit Source — User / Console / Profile / Import / Reset.",
            "record_timestamp" to "Store Exact Timestamp — Millisecond-accurate edit time.",
            "allow_single_revert" to "One-Tap Restore Prior — Reverts one setting directly.",
            "filter_by_setting" to "Filter by Setting ID — Inspect full history of one toggle.",
            "filter_by_source" to "Filter by Change Source — Isolate Console or Import edits.",
            "show_undo_depth" to "Show Undo/Redo Depth — Displays active stack pointers.",
            "persist_disk" to "Persist Audit Log on Disk — Survives app restarts cleanly.",
            "dedup_rapid_slider" to "Coalesce Slider Drag History — Saves final resting value only.",
            "export_history_json" to "Export History JSON — Structured change audit export.",
            "search_history" to "Search History Entries — Matches ID, old, or new values.",
            "keep_on_reset" to "Keep Audit Trail on Reset — Logs reset event at head.",
            "cap_entries" to "Bounded Disk History — Prevents unbounded file growth."
        ), listOf("Recent", "By Setting", "By Source"), "Max History", 250, "items")
    }

    b.cat("module_health", "Module Health Dashboard", DevCategoryGroup.DIAGNOSTICS, "Monitor initialization status, load time, errors, and last successful op.", "Mod Health") {
        toolSuite("mh", "Module Health", listOf(
            "health_home" to "Health: Home Tab — Checks logo, theme & trigger hook.",
            "health_flags" to "Health: Flags Explorer — Checks mapping load & search.",
            "health_comparator" to "Health: Mapping Comparator — Checks diff & update engine.",
            "health_changelog" to "Health: Changelogs & PDF — Checks Template 1, GG & PdfDoc.",
            "health_backup_merge" to "Health: Backup Merge Tool — Checks multi-file merge engine.",
            "health_ibackup" to "Health: iBackup Converter — Checks parser readiness.",
            "health_code2name" to "Health: Code-to-Name Tool — Checks lookup readiness.",
            "health_themes" to "Health: Theme Engine — Checks preset & font storage.",
            "health_room_db" to "Health: Room Database — Checks cache DB accessibility.",
            "health_dev_storage" to "Health: Dev Config Storage — Checks JSON checksum & dir.",
            "health_search_idx" to "Health: Dev Search Index — Checks token count & latency.",
            "health_pdf_engine" to "Health: PDF Renderer — Checks Android PdfDocument API.",
            "show_last_success" to "Show Last Success Time — Displays most recent clean op.",
            "compute_overall_pct" to "Show Overall Health Score — Aggregates healthy module ratio."
        ), listOf("All Modules", "Warnings", "Timings"), "Slow Alert (ms)", 500, "ms")
    }

    b.cat("benchmark_lab", "Performance Benchmark Lab", DevCategoryGroup.TESTING, "Repeatable local benchmarks for search, JSON, indexing, and storage.", "Bench Lab") {
        toolSuite("bl", "Benchmark Lab", listOf(
            "bench_search_index" to "Benchmark: Index Build — Measures indexing 2,100+ settings.",
            "bench_search_query" to "Benchmark: Search Queries — Measures 10-query avg latency.",
            "bench_json_format" to "Benchmark: JSON Format/Parse — Uses synthetic local dataset.",
            "bench_checksum" to "Benchmark: SHA-256 Hashing — Measures digest throughput.",
            "bench_config_save" to "Benchmark: Atomic Write — Measures sandbox JSON round-trip.",
            "bench_storage_scan" to "Benchmark: Storage Walk — Measures filesDir+cacheDir scan.",
            "bench_mapping_stats" to "Benchmark: Mapping Stats — Measures active mapping count pass.",
            "bench_contrast_math" to "Benchmark: WCAG Math — Measures luminance calculations.",
            "save_baseline" to "Save Benchmark Baseline — Stores reference for future runs.",
            "compare_baseline" to "Show Delta vs Baseline — Displays faster/slower ms %.",
            "show_mem_delta" to "Record Heap Delta (KB) — Tracks allocation across test run.",
            "show_hz_annotation" to "Annotate Active Display Hz — Notes screen rate during run.",
            "export_bench_report" to "Export Benchmark Report — Writes clean timing report.",
            "warn_low_bat_run" to "Warn Running Low Battery — Caution below 15% charge."
        ), listOf("Quick Suite", "Deep Suite", "Search Only"), "Iterations", 5, "runs", "launch_bench", "Open Benchmark Lab", "open_benchmark_lab")
    }

    b.cat("mem_leak_dash", "Memory Leak Investigation", DevCategoryGroup.DIAGNOSTICS, "Heap allocation trends, retention warnings, and safe test-session reports.", "Mem Leaks") {
        toolSuite("mld", "Memory Dashboard", listOf(
            "show_heap_used" to "Show Used Heap (MB) — `totalMemory - freeMemory` live.",
            "show_heap_max" to "Show Max Heap Limit (MB) — `Runtime.maxMemory()` live.",
            "show_native_alloc" to "Show Native Heap (MB) — `Debug.getNativeHeapAllocatedSize()`.",
            "show_device_ram" to "Show Total & Free RAM — `ActivityManager.MemoryInfo`.",
            "show_low_mem_flag" to "Show Low-Memory Flag — Live OS pressure indicator.",
            "capture_baseline_heap" to "Capture Heap Baseline — Sets reference before test actions.",
            "compute_delta_mb" to "Show Growth vs Baseline — Highlights unusual retention.",
            "warn_growth_25mb" to "Flag Growth >25MB — Advisory retention check banner.",
            "track_session_peaks" to "Track Peak Heap Used — Records high-water mark.",
            "allow_gc_hint" to "Trigger GC Hint Button — Runs System.gc() and logs delta.",
            "no_false_leak_claims" to "Honest Retention Labeling — Notes JVM GC timing variability.",
            "show_buffer_sizes" to "Show Dev Buffer Counts — Logs, console, history counts.",
            "export_mem_snapshot" to "Export Memory Report — Anonymous MB metrics only.",
            "sample_history" to "Keep Last 15 Heap Samples — Shows sparkline trend."
        ), listOf("Live Meters", "Baseline Diff", "Buffers"), "Warn Threshold", 80, "%", "launch_mem", "Open Memory Dashboard", "open_memory_dashboard")
    }

    b.cat("battery_analyzer", "Battery Usage Analyzer", DevCategoryGroup.DIAGNOSTICS, "App-managed workload monitoring and honest OS restriction reporting.", "Battery Lab") {
        toolSuite("ba", "Battery Analyzer", listOf(
            "show_level_pct" to "Show Current Battery % — Reads basic sticky battery intent.",
            "show_charging" to "Show Charging State — Plugged AC/USB/Wireless/Discharging.",
            "show_saver_active" to "Show Battery Saver Status — Reads PowerManager.isPowerSaveMode.",
            "show_temp_c" to "Show Battery Temp (If Exposed) — Reads tenthed °C when available.",
            "show_doze_status" to "Show Doze Exemption Status — Read-only OS power exemption.",
            "show_workload_tier" to "Estimate App Workload Tier — Low / Moderate / High estimate.",
            "show_active_job_ms" to "Sum Active Job Compute Time — Total ms of tracked tasks.",
            "show_amoled_saving" to "Show AMOLED Pure-Black Status — OLED pixel-off efficiency.",
            "show_zero_wakelock" to "Confirm Zero WakeLocks — Verifies clean sleep behavior.",
            "show_zero_bg_gps" to "Confirm Zero Bg Sensors — Verifies no GPS/sensor drain.",
            "explain_os_limits" to "Explain Restricted mAh Stats — Android restricts per-app mAh.",
            "show_saver_tips" to "Show Efficiency Tips — Practical settings suggestions.",
            "auto_throttle_saver" to "Auto-Throttle on Saver — Slows live polls when Saver on.",
            "export_power_note" to "Include Power State in Report — Basic anonymous state only."
        ), listOf("Live State", "Workload", "Tips"), "Low Warn %", 20, "%", "launch_bat", "Open Battery Analyzer", "open_battery_analyzer")
    }

    b.cat("storage_analyzer", "Advanced Storage Analyzer", DevCategoryGroup.DIAGNOSTICS, "File-size distribution, largest files, duplicate check, and cleanup preview.", "Storage Lab") {
        toolSuite("sta", "Storage Analyzer", listOf(
            "show_statfs_free" to "Show Volume Free Space — Exact `StatFs` available bytes.",
            "show_app_total" to "Show Total App Data Bytes — `filesDir` + `cacheDir` total.",
            "show_bucket_dist" to "File-Size Distribution — `<10KB`, `10KB–1MB`, `>1MB` counts.",
            "show_largest_list" to "Rank Largest Files — Lists top accessible files by size.",
            "find_tmp_files" to "Detect Temporary Files — Flags leftover `.tmp` artifacts.",
            "find_zero_byte" to "Detect Zero-Byte Files — Highlights suspicious empty files.",
            "find_dups_hash" to "Opt-In Duplicate Hash Scan — Checks identical files by SHA-256.",
            "show_dir_breakdown" to "Per-Folder Byte Breakdown — Room, Dev, Theme, Changelog, Cache.",
            "preview_cleanup" to "Cleanup Byte Preview — Exact reclaimable bytes before delete.",
            "protect_user_files" to "Protect Backups & Mappings — Never marks user data clearable.",
            "show_ext_status" to "Check External Cache State — Reports mounted/unavailable.",
            "cache_scan_briefly" to "Debounce Rapid Re-Scans — Avoids redundant disk walks.",
            "show_human_exact" to "Show Human & Exact Bytes — e.g. `1.42 MB (1,488,120 B)`.",
            "export_storage_txt" to "Export Storage Summary — Redacts full paths cleanly."
        ), listOf("Breakdown", "Largest", "Duplicates"), "Top Files", 15, "files", "launch_sta", "Open Storage Analyzer", "open_storage_analyzer")
    }

    b.cat("integrity_center", "Data Integrity Center", DevCategoryGroup.SECURITY, "Configuration checksums, backup checks, mapping audits, and snapshots.", "Integrity") {
        toolSuite("ic", "Data Integrity", listOf(
            "verify_dev_checksum" to "Verify Dev Config SHA-256 — Checks persisted JSON integrity.",
            "verify_profiles_json" to "Validate profiles.json — Confirms readable profile store.",
            "verify_history_json" to "Validate history.json — Confirms readable audit trail.",
            "verify_notes_json" to "Validate notes.json — Confirms readable developer notes.",
            "verify_active_mapping" to "Check Active Mapping Syntax — Quick structural audit.",
            "verify_room_quick" to "Run Room DB quick_check — Verifies SQLite page integrity.",
            "verify_catalog_ids" to "Verify 2,100+ Unique IDs — Ensures zero duplicate setting IDs.",
            "verify_dep_links" to "Verify Dependency Targets — Ensures all parent IDs exist.",
            "verify_export_roundtrip" to "Test Export/Import Round-Trip — Verifies JSON serialization.",
            "create_good_snapshot" to "Save Verified Snapshot — Creates SHA-256-tagged backup.",
            "compare_last_snapshot" to "Check Drift Since Snapshot — Shows changed keys count.",
            "verify_templates" to "Check Changelog Templates — Confirms T1 & GG defaults intact.",
            "show_last_audit_time" to "Show Last Audit Timestamp — Tracks freshness of checks.",
            "export_integrity_rep" to "Export Integrity Report — Writes verifiable pass/fail log."
        ), listOf("All Checks", "Config Only", "Storage"), "Max Issues", 50, "items")
    }

    b.cat("test_center", "Automated Test Center", DevCategoryGroup.TESTING, "Reusable local QA suites for search, JSON, mapping, backups, and config.", "Test Center") {
        toolSuite("tc", "Test Center", listOf(
            "suite_search" to "Suite: Dev Search Engine — Tests index, partial, alias, ID search.",
            "suite_catalog" to "Suite: Catalog Uniqueness — Verifies 2,000+ unique non-dup IDs.",
            "suite_config_io" to "Suite: Config Persistence — Tests serialize/deserialize round-trip.",
            "suite_migration" to "Suite: Schema Migration — Tests v1→v2 upgrade path.",
            "suite_json_lab" to "Suite: JSON Validation — Tests format, minify, error detection.",
            "suite_mapping" to "Suite: Mapping Integrity — Tests active mapping structure.",
            "suite_contrast" to "Suite: WCAG Contrast Math — Verifies exact luminance ratios.",
            "suite_console" to "Suite: Console Commands — Verifies core CLI verbs safely.",
            "suite_privacy" to "Suite: Privacy Redaction — Tests email/path/token masking.",
            "suite_undo_redo" to "Suite: Undo/Redo Logic — Tests rollback & redo accuracy.",
            "keep_run_history" to "Store Test Run History — Retains pass/fail records locally.",
            "show_failure_detail" to "Show Detailed Failure Reason — Inline diagnostics per check.",
            "export_test_report" to "Export Test Result Report — Generates shareable summary.",
            "run_all_on_demand" to "One-Tap Run Full Suite — Executes all checks off main thread."
        ), listOf("All Suites", "Core Only", "Failed Only"), "Suite Cap", 25, "runs", "launch_tc", "Run Automated Test Suite", "run_test_suite")
    }

    b.cat("scheduled_diag", "Scheduled Diagnostics", DevCategoryGroup.DIAGNOSTICS, "Optional in-session periodic diagnostic checks with toggleable alerts.", "Sched Diag") {
        toolSuite("sd", "Scheduled Diagnostics", listOf(
            "enabled" to "Enable In-Session Checks — Runs lightweight checks while app open.",
            "check_storage_tick" to "Check Free Storage Periodically — Alerts on low disk space.",
            "check_cache_tick" to "Check Cache Bloat Periodically — Advises temp cleanup.",
            "check_checksum_tick" to "Verify Config Checksum — Checks file health gently.",
            "check_errors_tick" to "Check Error Spike Count — Notes sudden repeat errors.",
            "notify_on_issue" to "Optional Alert Notification — Off by default; respects OS perm.",
            "skip_on_saver" to "Skip During Battery Saver — Saves battery automatically.",
            "skip_on_low_bat" to "Skip Below 20% Battery — Defers non-urgent checks.",
            "show_next_run" to "Show Next Check Time — Displays countdown while active.",
            "show_last_outcome" to "Show Last Run Summary — Displays pass/warn badge.",
            "no_alarm_wakeups" to "Zero Background Wakeups — Runs only during active app use.",
            "allow_manual_run" to "Allow Manual Trigger Now — Executes check immediately.",
            "log_scheduled_runs" to "Log Check Results — Appends concise entry to Timeline.",
            "quiet_if_healthy" to "Stay Silent When All Pass — Only notifies if warning found."
        ), listOf("In-Session Only", "Manual Only"), "Interval (min)", 30, "min")
    }

    b.cat("dev_notes", "Developer Notes", DevCategoryGroup.WORKSPACE, "Attach persistent notes to setting IDs, modules, test results, and profiles.", "Dev Notes") {
        toolSuite("dn", "Developer Notes", listOf(
            "enable_notes" to "Enable Persistent Notes — Saves notes under `developer_options/notes.json`.",
            "attach_to_settings" to "Notes on Setting IDs — Star/note any of the 2,100+ settings.",
            "attach_to_modules" to "Notes on Modules — Record findings for inspectors/tools.",
            "attach_to_tests" to "Notes on Test Results — Annotate benchmark or QA runs.",
            "attach_to_profiles" to "Notes on Profiles — Document why a preset was saved.",
            "show_note_badge" to "Show Badge on Noted Items — Quick visual hint inside lists.",
            "search_notes" to "Search Saved Notes — Matches note text and target ID.",
            "show_updated_time" to "Show Last Edited Time — Tracks note freshness.",
            "confirm_delete_note" to "Confirm Note Deletion — Prevents losing long scratch notes.",
            "copy_note_text" to "One-Tap Copy Note — Copies cleanly to clipboard.",
            "export_notes_txt" to "Export All Notes — Clean Markdown/text dump.",
            "include_in_backup" to "Include Notes in Full Export — Optional bundle toggle.",
            "keep_on_dev_reset" to "Keep Notes on Factory Reset — Protects manual memos.",
            "timestamp_new_note" to "Auto-Stamp New Notes — Records creation date/time."
        ), listOf("All Notes", "Settings", "Modules", "Tests"), "Max Notes", 200, "notes", "launch_notes", "Open Developer Notes", "open_dev_notes")
    }

    b.cat("personal_ws", "Personal Developer Workspace", DevCategoryGroup.WORKSPACE, "Pinned tools, favorites, recent diagnostics, and customizable shortcuts.", "Workspace") {
        toolSuite("pws", "Personal Workspace", listOf(
            "show_pinned_tools" to "Show Pinned Tools Grid — Quick launch cards at top of Dashboard.",
            "show_favorite_settings" to "Show Favorite Settings — Direct toggles inside Workspace.",
            "show_recent_diag" to "Show Recent Diagnostics — Last 3 checks/benchmarks run.",
            "show_saved_profiles" to "Show Saved Profiles Strip — One-tap switch between presets.",
            "show_frequent_settings" to "Show Frequently Edited — Auto-ranks most-toggled options.",
            "show_custom_label" to "Show Workspace Custom Name — Reads `custom_settings.workspace_name`.",
            "compact_shortcuts" to "Compact Shortcut Grid — Fits more quick links per row.",
            "allow_pin_modules" to "Allow Pinning Inspectors — Star any inspector/tool card.",
            "show_usage_hint" to "Show Quick Usage Hint — Displays local open/change count.",
            "show_last_backup_note" to "Show Last Config Snapshot — Quick access to rollback point.",
            "show_quick_console" to "Show Console Quick Prompt — Jump straight to CLI commands.",
            "show_quick_search" to "Show Top Keyword Chips — One-tap favorite searches.",
            "reset_pins_only" to "Reset Pins Only Option — Leaves settings completely intact.",
            "sync_density" to "Follow Layout Density — Respects Compact/Standard/Expanded."
        ), listOf("Balanced", "Compact", "Shortcuts First"), "Pinned Cap", 12, "items")
    }

    b.cat("quick_actions", "Quick Actions Panel", DevCategoryGroup.WORKSPACE, "One-tap utilities for cache clear, mapping audit, report export, and restore.", "Quick Acts") {
        toolSuite("qa", "Quick Actions", listOf(
            "act_clear_cache" to "Show: Clear Safe Cache — One-tap temp cache cleanup.",
            "act_validate_mapping" to "Show: Validate Mapping — Instant active mapping audit.",
            "act_check_backup" to "Show: Check Backup Integrity — Runs structural backup scan.",
            "act_export_report" to "Show: Export Diag Report — Exports redacted report.",
            "act_restore_snapshot" to "Show: Restore Snapshot — Opens rollback picker.",
            "act_open_console" to "Show: Open Console — Jumps directly to Dev Console.",
            "act_open_json" to "Show: Open JSON Lab — Jumps directly to JSON Playground.",
            "act_run_tests" to "Show: Run Self-Tests — Triggers automated test suite.",
            "act_rebuild_index" to "Show: Rebuild Search Index — Re-indexes catalog & reports ms.",
            "act_toggle_safe" to "Show: Toggle Safe Mode — Safely toggles recovery flag.",
            "act_gc_hint" to "Show: Memory GC Hint — Requests JVM GC and logs delta.",
            "act_lock_now" to "Show: Lock Dev Options — Immediately locks if PIN configured.",
            "confirm_destructive" to "Confirm Destructive Actions — Guards clear/reset/restore.",
            "show_action_feedback" to "Toast Result Immediately — Concise success/failure notice."
        ), listOf("Grid", "List", "Compact Chips"), "Max Actions", 12, "actions")
    }

    b.cat("command_palette", "Advanced Command Palette", DevCategoryGroup.WORKSPACE, "Searchable internal action launcher with history, favorites, and confirmation.", "Palette") {
        toolSuite("cpal", "Command Palette", listOf(
            "enable_palette" to "Enable Command Palette — Unlocks quick-jump launcher (Ctrl+Shift+P).",
            "fuzzy_match" to "Fuzzy Action Matching — Matches partial command phrases.",
            "show_cmd_history" to "Show Recent Commands — Surfaces last executed actions first.",
            "show_favorite_cmds" to "Pin Favorite Commands — Stars top actions to top of palette.",
            "confirm_destructive" to "Confirm Destructive Commands — Prompts before resets/clears.",
            "close_on_run" to "Auto-Close After Running — Returns cleanly to target screen.",
            "search_settings_too" to "Include Setting Shortcuts — Jump to any of 2,100+ settings.",
            "search_inspectors" to "Include Inspectors & Tools — Launch any inspector from palette.",
            "show_shortcut_chords" to "Display Shortcut Hints — Shows Ctrl+... chords on rows.",
            "show_category_badge" to "Show Action Category Tag — Labels Tool / Nav / Diag / Reset.",
            "keyboard_arrows" to "Arrow/Enter Keyboard Nav — Supports hardware keyboards.",
            "esc_to_dismiss" to "Esc/Back Dismisses Palette — Clean modal closing.",
            "log_palette_runs" to "Log Palette Actions — Records command triggers in Timeline.",
            "clear_cmd_history" to "Clear Command History — Resets recent palette list."
        ), listOf("All Actions", "Tools Only", "Favorites"), "History Cap", 20, "cmds", "launch_palette", "Open Command Palette", "open_command_palette")
    }

    b.cat("dashboard_builder", "Custom Dashboard Builder", DevCategoryGroup.WORKSPACE, "Toggle, reorder, and customize diagnostic widgets on the Dev Dashboard.", "Dash Build") {
        toolSuite("dbld", "Dashboard Builder", listOf(
            "w_system_summary" to "Widget: System Summary — App/Android/model/RAM overview.",
            "w_memory_storage" to "Widget: Memory & Storage — Live heap & StatFs meters.",
            "w_display_render" to "Widget: Display & Rendering — Refresh rate & density info.",
            "w_module_health" to "Widget: Module Health — Status grid of MetaTools modules.",
            "w_quick_actions" to "Widget: Quick Actions — One-tap diagnostic buttons.",
            "w_recommendations" to "Widget: Recommendations — Optional smart config suggestions.",
            "w_recent_errors" to "Widget: Recent Errors — Latest grouped exceptions.",
            "w_workspace" to "Widget: Personal Workspace — Pinned tools & favorites.",
            "w_usage_analytics" to "Widget: Local Usage Analytics — Local-only usage counters.",
            "allow_reorder" to "Allow Reordering Widgets — Move up/down arrows per widget.",
            "show_widget_borders" to "Show Subtle Widget Borders — Crisp AMOLED card framing.",
            "auto_hide_empty" to "Collapse Empty Widgets — Hides empty error card cleanly.",
            "compact_metrics" to "Compact Metric Tiles — Shows 2–3 KPIs per row.",
            "restore_default_btn" to "Show Restore Default Layout — One-tap default order reset."
        ), listOf("Standard", "Compact", "Minimal"), "Visible Widgets", 9, "widgets")
    }

    b.cat("localization_insp", "Localization Inspector", DevCategoryGroup.INSPECTORS, "Inspect active locale, languages, RTL direction, and overflow checks.", "Locale Insp") {
        toolSuite("li", "Localization Inspector", listOf(
            "show_active_locale" to "Show Active Locale (BCP-47) — Displays primary language tag.",
            "show_locale_list" to "Show Fallback Locale Chain — Displays full OS locale list.",
            "show_rtl_flag" to "Show Layout Direction — Reports LTR vs RTL layout mode.",
            "check_missing_strings" to "Audit Missing Key Fallbacks — Notes English-default fallback.",
            "check_pseudo_overflow" to "Preview +35% Longer Strings — Checks truncation resilience.",
            "show_number_format" to "Show Decimal/Grouping Symbol — Checks locale numeric style.",
            "show_currency_sample" to "Show Locale Format Sample — Previews locale formatting rules.",
            "check_per_app_lang" to "Check Android 13+ Per-App Lang — Reports OS API capability.",
            "check_unicode_bidi" to "Check Bidi Flag ID Safety — Verifies IDs stay readable.",
            "check_casing_rules" to "Verify Locale.ROOT for Keys — Avoids Turkish-i ID bugs.",
            "show_script_tag" to "Show Writing Script Tag — Displays Latn/Arab/Deva etc.",
            "show_country_region" to "Show Region Code — Displays ISO country subtag.",
            "check_font_coverage" to "Verify Script Glyph Coverage — Notes fallback fonts cleanly.",
            "export_locale_diag" to "Include Locale in Diag Report — Basic language tag only."
        ), listOf("Active", "Overflow Test", "Fallback"), "Expansion %", 35, "%")
    }

    b.cat("datetime_tester", "Date & Time Formatting Tester", DevCategoryGroup.TESTING, "Preview locale date/time patterns, ISO-8601, epoch ms, and timezones.", "Date/Time") {
        toolSuite("dt", "Date/Time Tester", listOf(
            "preview_iso8601" to "Preview ISO-8601 Output — Standard sortable log timestamp.",
            "preview_local_short" to "Preview Locale Short Format — Matches device date preference.",
            "preview_local_long" to "Preview Locale Long Format — Full month & weekday preview.",
            "preview_utc" to "Preview UTC Timestamp — Compares local vs UTC side-by-side.",
            "preview_epoch_ms" to "Preview Epoch Milliseconds — Displays current System time ms.",
            "preview_24h_vs_12h" to "Compare 12h vs 24h Format — Tests OS `is24HourFormat()`.",
            "preview_custom_pattern" to "Test Custom Format Pattern — Validates SimpleDateFormat safely.",
            "show_timezone_offset" to "Show UTC Offset (e.g. -08:00) — Reports DST & offset.",
            "show_timezone_id" to "Show Zone ID Name — e.g. America/Los_Angeles.",
            "validate_bad_pattern" to "Safe Invalid Pattern Error — Catches IllegalArgumentException.",
            "preview_relative" to "Preview Relative Time Labels — Just now / 5m ago / Yesterday.",
            "preview_filename_safe" to "Preview Filename Timestamp — Safe yyyyMMdd_HHmm format.",
            "copy_formatted" to "Copy Formatted Result — One-tap clipboard copy.",
            "show_dst_flag" to "Show Daylight Saving Status — Displays active DST flag."
        ), listOf("All Formats", "ISO/UTC", "Custom"), "Sample Offset", 0, "hrs")
    }

    b.cat("migration_insp", "Data Migration Inspector", DevCategoryGroup.WORKSPACE, "Preview config schema upgrades, detect legacy formats, snapshot safely.", "Migration") {
        toolSuite("mi", "Migration Inspector", listOf(
            "show_current_schema" to "Show Active Schema (v2) — Displays DevOptionsConfigFile version.",
            "preview_v1_to_v2" to "Preview v1 → v2 Migration — Shows key renames & defaults.",
            "detect_old_format" to "Detect Legacy Unversioned JSON — Handles missing schemaVersion.",
            "detect_unknown_keys" to "List Unrecognized Keys — Preserves without crashing.",
            "detect_deprecated_keys" to "Highlight Deprecated Keys — Never silently deletes old keys.",
            "auto_snapshot_first" to "Snapshot Before Migration — Guarantees instant rollback.",
            "validate_migrated" to "Verify Migrated Output — Validates bounds & checksum.",
            "dry_run_migration" to "Allow Dry-Run Preview — Inspects migration without saving.",
            "show_migration_log" to "Record Migration History — Logs schema transitions cleanly.",
            "block_downgrade_warn" to "Warn Future Schema Import — Alerts if file schema > v2.",
            "preserve_favorites" to "Preserve Favorites on Upgrade — Retains stars & pins.",
            "preserve_profiles" to "Preserve Profiles on Upgrade — Retains saved presets.",
            "preserve_notes" to "Preserve Notes on Upgrade — Retains saved annotations.",
            "export_mig_preview" to "Export Migration Preview — Clean compatibility report."
        ), listOf("Preview", "Dry Run", "Legacy"), "Schema Ver", 2, "v", "launch_mig", "Open Migration Inspector", "open_migration_inspector")
    }

    b.cat("update_compat", "Update Compatibility Center", DevCategoryGroup.WORKSPACE, "Compare installed app v3.42.76 with config schema and deprecated keys.", "Update Compat") {
        toolSuite("ucm", "Update Compatibility", listOf(
            "compare_app_vs_schema" to "Compare App vs Schema Ver — Checks v3.42.76 ↔ Schema v2.",
            "flag_deprecated" to "Highlight Deprecated Options — Keeps visible with clear note.",
            "flag_new_in_342" to "Highlight New in v3.42.76 — Badges newly added Dev Options.",
            "check_changelog_ver" to "Verify Changelog Designs — Confirms T1/GG compatibility.",
            "check_backup_compat" to "Verify Backup Isolation — Confirms backups unaffected.",
            "check_room_ver" to "Verify Room DB Version — Displays `metatools_cache.db` v1.",
            "check_theme_compat" to "Verify Theme Config Version — Confirms theme store readable.",
            "check_import_fwd" to "Forward-Compatible Imports — Skips unknown future keys.",
            "no_auto_delete" to "Never Auto-Delete Old Keys — Warns user before cleanup.",
            "show_release_summary" to "Show v3.42.76 Summary — Notes hidden Dev Options release.",
            "check_downgrade_safe" to "Warn Config Downgrade — Protects newer schema data.",
            "export_compat_check" to "Export Update Report — Concise compatibility checklist.",
            "log_upgrade_event" to "Log First Run After Update — Records version change locally.",
            "verify_assets_intact" to "Verify Brand Assets — Confirms logo & XML icons intact."
        ), listOf("Summary", "Deprecated", "Added"), "App Code", 34276, "code")
    }

    b.cat("a11y_testing_ctr", "Accessibility Testing Center", DevCategoryGroup.TESTING, "Actionable checks for labels, 48dp targets, focus, scaling, and contrast.", "A11y Test") {
        toolSuite("atc", "A11y Testing Center", listOf(
            "run_label_audit" to "Check Screen Reader Labels — Audits contentDescription coverage.",
            "run_touch_audit" to "Check 48dp Touch Targets — Checks interactive target rules.",
            "run_contrast_audit" to "Check WCAG AA Contrast — Evaluates active theme colors.",
            "run_focus_audit" to "Check Keyboard Focus Flow — Evaluates Tab/Arrow traversal.",
            "run_scale_130" to "Simulate 1.3x Text Scale — Checks wrapping & clipping.",
            "run_scale_150" to "Simulate 1.5x Text Scale — Checks large text resilience.",
            "run_color_indep" to "Check Non-Color Indicators — Verifies icons/text back color.",
            "run_motion_check" to "Check Reduce Motion Option — Verifies zero-motion fallback.",
            "run_error_clarity" to "Check Error Message Clarity — Checks actionable phrasing.",
            "run_rtl_check" to "Check RTL Mirroring Status — Confirms manifest supportsRtl.",
            "show_pass_ratio" to "Show A11y Pass Score % — Summarizes checklist progress.",
            "keep_audit_history" to "Log Audit Runs — Saves results in Activity Timeline.",
            "copy_a11y_report" to "Copy A11y Summary — Clean clipboard summary.",
            "export_a11y_txt" to "Export A11y Report — Shareable accessibility report."
        ), listOf("Full Check", "Contrast", "Scaling"), "Min Touch", 48, "dp", "launch_a11y_t", "Open A11y Testing Center", "open_a11y_center")
    }

    b.cat("offline_diag", "Offline Diagnostics Mode", DevCategoryGroup.DIAGNOSTICS, "Complete local diagnostics and testing requiring zero internet access.", "Offline Mode") {
        toolSuite("od", "Offline Diagnostics", listOf(
            "force_offline" to "Force Offline-Only Diagnostics — Guarantees zero network traffic.",
            "local_json_suite" to "Local JSON Validation — Runs fully on device CPU.",
            "local_mapping_suite" to "Local Mapping Audit — Inspects bundled/custom mapping.",
            "local_backup_suite" to "Local Backup Integrity — Checks accessible files locally.",
            "local_db_suite" to "Local Room DB Check — Runs SQLite PRAGMAs locally.",
            "local_storage_suite" to "Local Storage Analysis — Walks app dirs offline.",
            "local_contrast_suite" to "Local WCAG Analyzer — Pure math luminance checks.",
            "local_bench_suite" to "Local Benchmark Lab — Repeatable offline timing runs.",
            "local_console_suite" to "Local Dev Console — All CLI commands work offline.",
            "local_export_file" to "Local SAF File Export — Saves JSON/TXT reports offline.",
            "show_offline_badge" to "Show Offline-Ready Pill — Highlights air-gapped safety.",
            "skip_dns_probe" to "Skip DNS Probes Offline — Avoids wait timeouts offline.",
            "mock_api_routing" to "Route API Lab to Local Mock — Keeps API testing usable.",
            "log_offline_runs" to "Log Offline Runs Locally — Persists results on device."
        ), listOf("Auto", "Force Offline"), "Max Tests", 50, "tests")
    }

    b.cat("privacy_insp", "Privacy Inspector", DevCategoryGroup.SECURITY, "Scan diagnostic exports for sensitive info and apply redaction rules.", "Privacy Insp") {
        toolSuite("prv", "Privacy Inspector", listOf(
            "scan_emails" to "Scan Email Patterns — Detects & redacts email addresses.",
            "scan_paths" to "Scan Absolute File Paths — Masks `/data/user/0/...` paths.",
            "scan_tokens" to "Scan Token/Secret Patterns — Masks Bearer/key/secret tokens.",
            "scan_ips" to "Scan IP Addresses — Masks IPv4/IPv6 strings in logs.",
            "scan_urls" to "Scan Query Parameters — Strips sensitive URL query values.",
            "scan_flag_names" to "Opt-In Flag Name Masking — Replaces names with short tags.",
            "scan_backup_vals" to "Always Mask Backup Values — Omits raw backup payloads.",
            "show_match_count" to "Show Redacted Item Count — Displays count before sharing.",
            "preview_before_share" to "Preview Redacted Output — Inspect sanitized text first.",
            "confirm_share" to "Confirm External Sharing — Explicit user tap before Share.",
            "allow_custom_redact" to "Custom Redact Keyword — User-defined extra word to mask.",
            "zero_tracking_badge" to "Zero External Tracking — Confirms 100% local processing.",
            "audit_permissions" to "Audit Privacy Permissions — Confirms zero contacts/location.",
            "copy_sanitized" to "Copy Redacted Text Only — Safe clipboard helper."
        ), listOf("Strict Redact", "Standard", "Preview Diff"), "Rules Active", 8, "rules", "launch_priv", "Open Privacy Inspector", "open_privacy_inspector")
    }

    b.cat("export_center_dev", "Developer Export Center", DevCategoryGroup.WORKSPACE, "Dedicated export profiles for logs, diagnostics, config, benchmarks, tests.", "Export Ctr") {
        toolSuite("ecd", "Dev Export Center", listOf(
            "prof_logs" to "Profile: Redacted Logs — Exports filtered Developer log buffer.",
            "prof_diagnostics" to "Profile: System Diagnostics — Exports device/mem/storage report.",
            "prof_config" to "Profile: Dev Config JSON — Exports full schema v2 settings.",
            "prof_benchmarks" to "Profile: Benchmark Report — Exports repeatable timing runs.",
            "prof_tests" to "Profile: Test Results — Exports automated suite summary.",
            "prof_backup_meta" to "Profile: Backup Metadata — Counts & hashes only (no values).",
            "prof_diff" to "Profile: Config Diff — Exports current vs defaults delta.",
            "prof_timeline" to "Profile: Activity Timeline — Exports timestamped change log.",
            "include_checksum" to "Append SHA-256 Checksum — Verifies integrity of exports.",
            "apply_privacy" to "Auto-Apply Privacy Redaction — Masks emails/paths/tokens.",
            "pretty_json" to "Pretty-Print JSON Exports — Human-readable indented output.",
            "timestamp_names" to "Add Timestamp to Filenames — Prevents accidental overwrites.",
            "use_saf_default" to "Use Android SAF Save Picker — Zero storage perms required.",
            "verify_after_write" to "Verify Non-Empty Output — Confirms flush & byte count."
        ), listOf("Config JSON", "Full Diag TXT", "Logs TXT", "Benchmarks"), "Format Cap", 50, "files", "launch_exp_c", "Export Developer Config", "export_dev_config")
    }

    b.cat("import_center_dev", "Developer Import Center", DevCategoryGroup.WORKSPACE, "Validate, preview, detect duplicates, and safely recover imported dev configs.", "Import Ctr") {
        toolSuite("icd", "Dev Import Center", listOf(
            "validate_syntax" to "Pre-Validate JSON Syntax — Catches errors before touching state.",
            "validate_schema" to "Validate Schema Version — Supports v1 migration & v2 native.",
            "validate_checksum" to "Check Embedded Checksum — Warns if checksum mismatches.",
            "preview_diff_first" to "Preview Diff Before Apply — Shows modified/unknown counts.",
            "detect_dup_profiles" to "Detect Duplicate Profiles — Prevents accidental overwrite.",
            "detect_unsupported" to "Skip Unsupported API Keys — Protects older OS devices.",
            "snapshot_before" to "Auto-Snapshot Current First — Enables instant undo/rollback.",
            "ignore_unknown" to "Preserve Stability on New Keys — Ignores unrecognized keys.",
            "strict_bounds" to "Clamp Out-of-Range Numbers — Safely bounds slider/number vals.",
            "allow_paste_import" to "Allow Paste JSON Import — Import small config via clipboard.",
            "allow_saf_import" to "Allow SAF File Import — Import `.json` via system picker.",
            "log_import_audit" to "Record Import in Timeline — Logs source & applied count.",
            "warn_risky_flags" to "Warn Imported Risky Flags — Lists risky options in preview.",
            "auto_rollback_fail" to "Rollback on Partial Error — Leaves prior config untouched."
        ), listOf("Prompt Diff", "Merge Modified", "Replace All"), "Max Size KB", 512, "KB", "launch_imp_c", "Import Developer Config", "import_dev_config")
    }

    b.cat("reset_center", "Advanced Reset Center", DevCategoryGroup.SECURITY, "Granular resets for settings, categories, experiments, dashboards, profiles.", "Reset Ctr") {
        toolSuite("rc", "Reset Center", listOf(
            "protect_backups" to "Protect User Backups — Never deleted by any dev reset.",
            "protect_mappings" to "Protect Mapping Files — Never deleted by any dev reset.",
            "protect_room_cache" to "Protect Room DB Cache — Excluded from dev resets.",
            "confirm_every_reset" to "Require Confirm Dialogs — Guards every destructive reset.",
            "snapshot_before_all" to "Snapshot Before Full Reset — Allows undo after full wipe.",
            "opt_reset_single" to "Allow Single Setting Reset — Per-row restore default icon.",
            "opt_reset_category" to "Allow Category Reset — Resets one category header cleanly.",
            "opt_reset_exp" to "Allow Experiments-Only Reset — Disables all lab flags only.",
            "opt_reset_dash" to "Allow Dashboard Layout Reset — Restores 9 default widgets.",
            "opt_reset_profiles" to "Allow Profiles Reset — Clears saved presets only.",
            "opt_reset_search" to "Allow Search History Reset — Clears recent queries & stats.",
            "opt_reset_notes" to "Allow Notes Reset (Separate) — Opt-in only note deletion.",
            "opt_reset_logs" to "Allow Logs Reset — Clears internal log buffer only.",
            "log_all_resets" to "Audit All Reset Events — Records timestamped reset notice."
        ), listOf("Safe Granular", "Factory Dev Reset"), "Undo Window", 10, "steps", "launch_reset_all", "Reset All Developer Settings", "reset_all_dev")
    }

    b.cat("help_center", "Interactive Developer Help Center", DevCategoryGroup.WORKSPACE, "Searchable guides, setting explanations, compatibility notes, and FAQs.", "Help Ctr") {
        toolSuite("hc", "Help Center", listOf(
            "doc_getting_started" to "Guide: Opening & Hiding — Explains Home long-press & Back.",
            "doc_search_tips" to "Guide: Search Syntax — Partial, ID, alias, and filter tips.",
            "doc_safe_mode" to "Guide: Safe Mode & Recovery — How to recover safely.",
            "doc_privacy" to "Guide: Privacy Redaction — How sensitive data stays masked.",
            "doc_console" to "Guide: Console Commands — Complete CLI verb reference.",
            "doc_permissions" to "Guide: Android Restrictions — Why OS limits certain metrics.",
            "doc_profiles" to "Guide: Profiles & Snapshots — How to backup/diff presets.",
            "doc_benchmarks" to "Guide: Interpreting Timings — Reading ms/µs honestly.",
            "doc_json_lab" to "Guide: JSON Playground — Formatting, path & compare tips.",
            "doc_isolation" to "Guide: Data Isolation — Confirms backups/mappings untouched.",
            "doc_shortcuts" to "Guide: Keyboard Shortcuts — Lists hardware key chords.",
            "doc_troubleshoot" to "Guide: Troubleshooting — Common import/cache fixes.",
            "show_quick_tips" to "Show Contextual Tips — Brief help hints inside panels.",
            "searchable_articles" to "Include Docs in Dev Search — Finds help topics cleanly."
        ), listOf("Guides", "FAQ", "Commands"), "Articles", 12, "docs")
    }

    b.cat("usage_analytics", "Developer Usage Analytics", DevCategoryGroup.DIAGNOSTICS, "100% local usage counters with instant disable and wipe controls.", "Analytics") {
        toolSuite("ua", "Usage Analytics", listOf(
            "enable_local_stats" to "Enable Local Usage Tracking — Toggle off anytime for zero logs.",
            "count_opens" to "Count Panel Opens — Local session counter only.",
            "count_searches" to "Count Search Queries — Tracks search engine usage count.",
            "count_changes" to "Count Setting Changes — Tracks total configuration edits.",
            "count_diag_runs" to "Count Diagnostics Runs — Tracks health check executions.",
            "count_console_cmds" to "Count Console Commands — Tracks CLI command count.",
            "count_test_runs" to "Count Automated Tests — Tracks QA suite executions.",
            "show_last_open" to "Show Last Opened Timestamp — Local timestamp only.",
            "no_cloud_sync" to "Zero Cloud / External Upload — Strictly device-local JSON.",
            "no_identifiers" to "Zero Personal Identifiers — Stores integers only.",
            "show_summary_card" to "Display Widget on Dashboard — Toggleable workspace widget.",
            "allow_wipe_stats" to "One-Tap Wipe Analytics — Clears all counters immediately.",
            "wipe_on_disable" to "Offer Wipe When Disabled — Clean opt-out UX.",
            "export_stats_opt" to "Include Counts in Diag Export — Optional anonymous summary."
        ), listOf("Local Only", "Disabled"), "Retention", 365, "days")
    }

    b.cat("kbd_shortcuts", "Keyboard Shortcut Manager", DevCategoryGroup.NAVIGATION, "Manage hardware keyboard chords for supported tablet/Chromebook/DeX setups.", "Shortcuts") {
        toolSuite("kb", "Keyboard Shortcuts", listOf(
            "enable_shortcuts" to "Enable Keyboard Shortcuts — Activates hardware key listeners.",
            "chord_toggle_dev" to "Ctrl+Shift+D: Open/Hide Dev — Quick panel toggle chord.",
            "chord_focus_search" to "Ctrl+F: Focus Search Bar — Instant keyboard search.",
            "chord_palette" to "Ctrl+Shift+P: Command Palette — Launch searchable actions.",
            "chord_console" to "Ctrl+`: Open Dev Console — Jump straight to CLI.",
            "chord_diag" to "Ctrl+Shift+R: Quick Diag — Runs health check snapshot.",
            "chord_undo" to "Ctrl+Z: Undo Last Change — Steps back edit stack.",
            "chord_redo" to "Ctrl+Shift+Z: Redo Change — Re-applies undone edit.",
            "chord_esc" to "Esc: Close Modal / Clear — Ordered safe dismissal.",
            "show_chord_badges" to "Show Shortcut Badges — Displays chords on desktop/tablet.",
            "detect_hw_kbd" to "Detect Physical Keyboard — Checks Configuration.keyboard.",
            "prevent_text_conflict" to "Skip Chords While Typing — Avoids hijacking normal input.",
            "reset_default_chords" to "Restore Default Chords — Reverts custom key bindings.",
            "log_chord_triggers" to "Log Shortcut Invocations — Debug log for key events."
        ), listOf("Auto-Detect", "Always On", "Off"), "Active Chords", 9, "keys")
    }

    b.cat("layout_density_pin", "Density & Quick-Access Pin", DevCategoryGroup.WORKSPACE, "Compact/Expanded accessibility density and optional non-nav shortcut pin.", "Density & Pin") {
        toolSuite("ldp", "Density & Pin", listOf(
            "mode_compact" to "Compact Mode Preset — Tighter spacing, more rows per screen.",
            "mode_standard" to "Standard Mode Preset — Balanced Material 3 8dp rhythm.",
            "mode_expanded" to "Expanded A11y Preset — Generous padding & full descriptions.",
            "density_aware_chips" to "Density-Aware Filter Chips — Scales chip padding cleanly.",
            "density_aware_console" to "Density-Aware Console Text — Adjusts line height cleanly.",
            "pin_quick_shortcut" to "Show Floating Dev Pill on Home — Optional shortcut (off by default).",
            "never_bottom_nav" to "Keep Out of Bottom Nav Bar — Guarantees original 4 tabs intact.",
            "hide_pin_when_locked" to "Hide Pill When Locked — Preserves stealth when lock enabled.",
            "pin_corner_right" to "Place Pill Bottom-Right — Safe edge away from cards.",
            "pin_subtle_alpha" to "Subtle Translucent Pill — Unobtrusive AMOLED design.",
            "pin_long_press_hide" to "Long-Press Pill to Hide — Quick dismissal back to stealth.",
            "auto_adapt_tablet" to "Auto-Expand on Tablets — Uses comfortable padding on sw600dp+.",
            "remember_density" to "Persist Chosen Density — Survives app restarts cleanly.",
            "show_density_badge" to "Show Density Chip in Header — Quick visual confirmation."
        ), listOf("Standard", "Compact", "Expanded"), "Pill Opacity", 80, "%")
    }
}
