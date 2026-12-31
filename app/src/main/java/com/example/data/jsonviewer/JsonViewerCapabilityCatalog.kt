package com.example.data.jsonviewer

import com.example.model.JsonViewerCapability

/**
 * Verified catalog of 320 distinct JSON Viewer Pro capabilities spanning 10 functional domains.
 */
object JsonViewerCapabilityCatalog {

    private val domainSpecs: List<Pair<String, List<String>>> = listOf(
        "Tree Navigation" to listOf(
            "Lazy virtualized LazyColumn tree", "Expand single node", "Collapse single node",
            "Expand entire subtree", "Collapse entire subtree", "Expand all nodes",
            "Collapse all to root", "Expand to depth 1", "Expand to depth 2", "Expand to depth 3",
            "Depth indent guides", "Object child count badge", "Array length badge",
            "Empty object indicator", "Empty array indicator", "Root-level summary header",
            "Tap row to toggle expand", "Long-press node actions", "Jump to root node",
            "Jump to active search match", "Ancestor auto-expansion", "Keyboard-safe scrolling",
            "Preserve expanded node set", "Distinct object bracket styling", "Distinct array bracket styling",
            "Scroll to line / node", "Compact tree spacing", "Readable key-value alignment",
            "Fast node ID lookup", "Zero-copy child references", "Non-recursive flatten fallback option",
            "Instant reset view"
        ),
        "Search & Filtering" to listOf(
            "Debounced live search", "Search keys only", "Search values only", "Search keys & values",
            "Exact match toggle", "Partial substring match", "Case-sensitive toggle",
            "Case-insensitive default", "Regex pattern mode", "Invalid regex safe guard",
            "Filter by String type", "Filter by Number type", "Filter by Boolean type",
            "Filter by Null type", "Filter by Object type", "Filter by Array type",
            "Numbers-only quick filter", "Booleans-only quick filter", "Max depth filter",
            "Total match counter", "Next match navigation", "Previous match navigation",
            "Active match highlight", "All matches highlight", "Matching JSONPath list",
            "Tap match path to jump", "Clear search button", "Persistent search history",
            "Save custom search pattern", "Delete saved search pattern", "Cancellable background search",
            "500-match cap protection"
        ),
        "JSONPath Tools" to listOf(
            "Exact JSONPath display per node", "Dot-notation simple keys", "Bracket-notation special keys",
            "Array index path format", "Root '$' identifier", "One-tap copy JSONPath",
            "Jump-to-path input dialog", "Accept 'backup.50769[0]' syntax", "Accept '$.a.b[0]' syntax",
            "Auto-expand parent chain on jump", "Error feedback for unknown path", "Bookmark favorite paths",
            "Remove bookmarked path", "Quick jump from bookmarks", "Copy parent path",
            "Inspect node depth level", "Copy key name only", "Copy primitive value only",
            "Copy quoted string value", "Copy formatted node JSON", "Copy minified node JSON",
            "Copy array item by index", "Quoted property escaping", "Path breadcrumb ribbon",
            "MetaConfig backup key recognition", "_qe_overrides_ quick highlight", "Stable ID path detection",
            "SubFlag numeric key handling", "Unicode key path escaping", "Empty string key handling",
            "Root jump shortcut", "Path validation feedback"
        ),
        "Syntax & Rendering" to listOf(
            "Theme-aware key coloring", "Distinct string value tint", "Distinct number value tint",
            "Distinct boolean value tint", "Muted null value tint", "Structural punctuation shading",
            "Monospace code typography", "Adjustable font size (10–20sp)", "Increase font size button",
            "Decrease font size button", "Word wrap toggle", "Horizontal scroll mode",
            "Line numbers gutter", "Indented tree visual rhythm", "Solar Bold icon integration",
            "AMOLED dark theme support", "Light mode contrast compliance", "Instagram preset compatibility",
            "Graphite theme compatibility", "Readable error banner", "Duplicate key warning badge",
            "Dirty unsaved indicator dot", "Read-only lock badge", "Backup file badge",
            "Byte-size header badge", "Parse latency badge", "Type pill chips",
            "Selection-safe text preview", "High-contrast match highlight", "Truncated huge-string preview",
            "Full string inspect modal", "Reduced-motion friendly transitions"
        ),
        "Formatting & Editing" to listOf(
            "Raw text editor view", "Beautify with 2-space indent", "Beautify with 4-space indent",
            "Beautify with tab indent", "Compact single-line minify", "Sort object keys A–Z",
            "Format current document in place", "Custom format profiles", "Apply saved format profile",
            "Preserve original key order", "Escape control characters safely", "Unicode escape formatting",
            "BOM prefix stripping on parse", "Live edit dirty tracking", "Unsaved changes discard guard",
            "Revert to last saved text", "Paste JSON from clipboard", "Load JSON from device picker",
            "New blank JSON tab", "Save edits atomically to file", "Save As new JSON copy via SAF",
            "Pre-save validation warning", "Never silently overwrite original", "Clear editor with undo guard",
            "Line count live counter", "Character count live counter", "UTF-8 byte size counter",
            "Read-only toggle protection", "Copy entire formatted document", "Copy entire minified document",
            "Insert sample MetaConfig template", "Multi-tab document editing"
        ),
        "Validation & Diagnostics" to listOf(
            "Strict RFC 8259 parser", "Exact line number errors", "Exact column number errors",
            "JSONPath error context", "Unterminated string detection", "Unterminated object detection",
            "Unterminated array detection", "Trailing comma detection", "Invalid escape detection",
            "Invalid unicode \\uXXXX check", "Malformed number check", "Leading zero number rejection",
            "Missing colon diagnostic", "Unexpected trailing token check", "Unescaped control char check",
            "Duplicate object key detection", "Duplicate key count metric", "Nesting depth overflow guard",
            "Empty document warning", "Valid status green banner", "Invalid status error banner",
            "Diagnostics inspector sheet", "Severity tags (Error/Warning)", "Tap to inspect diagnostic line",
            "Quick Draft-07 schema inference", "Required field inference", "Integer vs number distinction",
            "Boolean & null schema typing", "Nested array item schema", "Copy validation report",
            "Safe error recovery without crash", "MetaConfig key integrity check"
        ),
        "Statistics & Metrics" to listOf(
            "Total UTF-8 byte count", "Formatted size display", "Total line count",
            "Total parsed node count", "Object count metric", "Array count metric",
            "String value count", "Number value count", "Boolean value count",
            "Null value count", "Maximum nesting depth", "Top-level key count",
            "Duplicate key total", "Parse time in milliseconds", "MetaConfig backup flag indicator",
            "_qe_overrides_ presence indicator", "Type distribution visual bars", "Percentage share per type",
            "Live recompute after edits", "Stats dedicated view tab", "Empty doc safe zero-stats",
            "Copy full stats summary", "Large-file threshold warning", "Quick root preview card",
            "Object vs array ratio", "Primitive vs container ratio", "Key count summary",
            "Active tab metadata card", "Document read-only status", "Dirty state summary",
            "Encoding note (UTF-8)", "Instant refresh stats button"
        ),
        "Large-File Engine" to listOf(
            "Background Dispatchers.IO parsing", "Non-blocking UI thread design", "Cancellable search jobs",
            "180ms search debounce", "Virtualized LazyColumn rows", "8 MB safe text guard",
            "Depth-limit recursion guard", "Zero-duplicate tree storage", "Compact flat-row list",
            "Efficient HashSet expansion state", "80-char primitive match preview", "O(1) key-based lookup map",
            "Memory-safe string builder", "Streaming InputStream reader", "Content-URI safe loading",
            "Local file direct loading", "Coroutines structured concurrency", "Graceful out-of-range error",
            "No main-thread file I/O", "Lazy node formatting on copy", "Bounded match collection (500)",
            "Fast single-pass tokenizer", "Low-allocation path builder", "Incremental flat list rebuild",
            "Smooth 60fps scroll keys", "Tab isolation per document", "Clean job cancel on close",
            "Safe empty-state recovery", "No ANR on huge JSON", "Efficient line-count scan",
            "Cached parse result state", "Fast cold-start initialization"
        ),
        "Export & Conversion" to listOf(
            "Convert JSON to CSV", "Auto-detect array-of-objects CSV", "Path/type/value fallback CSV",
            "RFC-safe CSV quote escaping", "Convert JSON to XML", "Safe XML tag sanitization",
            "XML entity escaping", "Generate Draft-07 JSON Schema", "Infer required object keys",
            "Export formatted JSON via SAF", "Export minified JSON via SAF", "Export CSV via SAF",
            "Export XML via SAF", "Export Schema via SAF", "Share document via Android sheet",
            "Share node snippet", "Copy CSV to clipboard", "Copy XML to clipboard",
            "Copy Schema to clipboard", "Save As new JSON file", "Pretty export 2-space option",
            "Pretty export 4-space option", "Sorted-key export option", "Backup-safe copy export",
            "Preserve original file intact", "UTF-8 output encoding", "Conversion preview sheet",
            "Empty doc export guard", "Invalid JSON export guard", "Shareable MIME type selection",
            "Auto-named export files", "Atomic local save writes"
        ),
        "Workspace & Integration" to listOf(
            "Direct launch from File Manager", "Android Open With JSON support", "Android Share JSON support",
            "Multi-document tab bar", "Switch open tabs smoothly", "Close individual tab",
            "Recent files history", "Reopen recent file shortcut", "Persistent viewer preferences",
            "Persistent favorite paths", "Cross-session JSON workspace state", "Persistent saved patterns",
            "Persistent format profiles", "Open Backup JSON in Flag Analysis", "Open Backup JSON in Merge Tool",
            "Open Backup JSON in Comparator", "Open JSON in Formatter", "Open JSON in Validator Pro",
            "Open JSON in Compare Tool", "Zero second file picker handoff", "Read-only external URI handling",
            "Expired permission error guidance", "Solar Bold consistent toolbar", "48dp accessible touch targets",
            "Semantic content descriptions", "Compose testTag automation hooks", "Adaptive max-width layout",
            "Status snackbar feedback", "Error recovery banners", "Capability explorer dialog",
            "Full offline local operation", "No cloud uploads or tracking"
        )
    )

    val all: List<JsonViewerCapability> by lazy {
        val list = ArrayList<JsonViewerCapability>(320)
        var counter = 1
        domainSpecs.forEach { (domain, items) ->
            items.forEach { title ->
                list.add(
                    JsonViewerCapability(
                        id = "JVP-${counter.toString().padStart(3, '0')}",
                        domain = domain,
                        title = title,
                        description = "$title in JSON Viewer Pro ($domain)."
                    )
                )
                counter++
            }
        }
        list
    }

    val domains: List<String> by lazy { domainSpecs.map { it.first } }
}
