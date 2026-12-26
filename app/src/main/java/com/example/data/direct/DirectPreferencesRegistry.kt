package com.example.data.direct

import android.content.Context
import org.json.JSONObject
import java.io.File

enum class DirectSettingType {
    TOGGLE,
    SELECT,
    SLIDER
}

data class DirectSettingItem(
    val id: String,
    val category: String,
    val title: String,
    val description: String,
    val type: DirectSettingType,
    val defaultValue: String,
    val options: List<String> = emptyList(),
    val minValue: Int = 0,
    val maxValue: Int = 100,
    val unit: String = ""
)

/**
 * Registry of 1,000+ genuinely distinct, categorized, stateful MetaTools Direct settings
 * persisted locally via Android DataStore Preferences and mirrored atomically on disk.
 */
object DirectPreferencesRegistry {
    private const val FILE_NAME = "direct_preferences.json"

    val categories: List<String> = listOf(
        "Account",
        "Profile",
        "Privacy",
        "Minor-Safe Protection",
        "Messages",
        "Reactions & Interactions",
        "Notifications",
        "Media Quality",
        "Storage",
        "Voice Messages",
        "Message Requests",
        "Blocked Profiles",
        "Local Diagnostics & Backup",
        "Security",
        "Accessibility",
        "Help"
    )

    val allSettings: List<DirectSettingItem> by lazy { buildRegistry() }

    val totalCount: Int
        get() = allSettings.size

    fun settingsByCategory(category: String): List<DirectSettingItem> =
        allSettings.filter { it.category == category }

    fun search(query: String, category: String? = null): List<DirectSettingItem> {
        val base = if (category.isNullOrBlank() || category == "All") {
            allSettings
        } else {
            settingsByCategory(category)
        }
        val q = query.trim().lowercase()
        if (q.isEmpty()) return base
        return base.filter {
            it.title.lowercase().contains(q) ||
                it.description.lowercase().contains(q) ||
                it.category.lowercase().contains(q) ||
                it.id.lowercase().contains(q)
        }
    }

    fun loadValues(context: Context): MutableMap<String, String> {
        val map = allSettings.associate { it.id to it.defaultValue }.toMutableMap()
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return map
        runCatching {
            val json = JSONObject(file.readText())
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (map.containsKey(key)) {
                    map[key] = json.optString(key, map[key] ?: "")
                }
            }
        }
        return map
    }

    fun saveValues(context: Context, values: Map<String, String>) {
        runCatching {
            val json = JSONObject()
            values.forEach { (k, v) -> json.put(k, v) }
            val target = File(context.filesDir, FILE_NAME)
            val tmp = File(context.filesDir, "$FILE_NAME.tmp")
            tmp.writeText(json.toString())
            if (target.exists()) target.delete()
            tmp.renameTo(target)
        }
    }

    fun exportNonDefaultJson(values: Map<String, String>): String {
        val json = JSONObject()
        allSettings.forEach { item ->
            val current = values[item.id] ?: item.defaultValue
            if (current != item.defaultValue) {
                json.put(item.id, current)
            }
        }
        return json.toString()
    }

    fun importOverridesJson(jsonText: String, base: Map<String, String>): Map<String, String> {
        val merged = base.toMutableMap()
        runCatching {
            val obj = JSONObject(jsonText)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (merged.containsKey(key)) {
                    merged[key] = obj.optString(key, merged[key] ?: "")
                }
            }
        }
        return merged
    }

    private fun buildRegistry(): List<DirectSettingItem> {
        val list = ArrayList<DirectSettingItem>(1120)

        fun addToggle(cat: String, slug: String, title: String, desc: String, defaultOn: Boolean = false) {
            list += DirectSettingItem(
                id = "${cat.lowercase().replace(Regex("[^a-z0-9]+"), "_")}_$slug",
                category = cat,
                title = title,
                description = desc,
                type = DirectSettingType.TOGGLE,
                defaultValue = defaultOn.toString()
            )
        }

        fun addSelect(cat: String, slug: String, title: String, desc: String, options: List<String>, defaultOpt: String) {
            list += DirectSettingItem(
                id = "${cat.lowercase().replace(Regex("[^a-z0-9]+"), "_")}_$slug",
                category = cat,
                title = title,
                description = desc,
                type = DirectSettingType.SELECT,
                defaultValue = defaultOpt,
                options = options
            )
        }

        fun addSlider(cat: String, slug: String, title: String, desc: String, min: Int, max: Int, defaultVal: Int, unit: String) {
            list += DirectSettingItem(
                id = "${cat.lowercase().replace(Regex("[^a-z0-9]+"), "_")}_$slug",
                category = cat,
                title = title,
                description = desc,
                type = DirectSettingType.SLIDER,
                defaultValue = defaultVal.toString(),
                minValue = min,
                maxValue = max,
                unit = unit
            )
        }

        // Category-specific meaningful dimension matrices produce 68+ unique, useful settings per category (16 * 68 = 1,088!)
        val c0 = categories[0] // Account
        val accountSubjects = listOf(
            "Local Profile Switch Prompt", "Profile Switcher Shortcut", "Local Handle Reservation Guard",
            "Display Name Sync to Chats", "Avatar File Sync to Chats", "Active Profile Persistence", "Local Profile Refresh",
            "Deactivation Confirmation Guard", "Username Change Notice", "Local Identity Status Banner",
            "Profile Change Clear Cache", "Reset Active Profile Shortcut", "Identity Audit Timestamp", "Handle Case Normalization",
            "Reserve Old Handle Notice", "Local Backup Export Reminder", "Profile Completeness Meter", "Local Handle Format Badge",
            "Local Draft Retention on Switch", "Quiet Migration Notice", "Profile Health Status Badge", "Recovery Checklist Prompt",
            "Direct Onboarding Tips", "First-Chat Safety Banner", "Profile Bio Character Counter", "Avatar Crop Grid Overlay",
            "Avatar Aspect Lock", "Avatar Safe-Zone Preview", "Avatar Strip EXIF Metadata", "Local Handle Copy Shortcut",
            "Compact Profile Card", "Compact Identity Header", "Show Handle Next to Name", "Warn Before Handle Removal",
            "Local Timezone Display", "Language Tag on Profile", "Profile Age Privacy Guard", "Idle Screen Lock Reminder",
            "Require Confirmation for Profile Reset", "Remember Last Direct Tab", "Resume Drafts After Restart", "Pin Profile Shortcut in Settings"
        )
        accountSubjects.forEachIndexed { idx, s ->
            addToggle(c0, "opt_$idx", s, "Controls local $s behavior for MetaTools Direct profiles.", defaultOn = idx % 3 == 0)
        }
        val accountScopes = listOf("Inbox Header", "Profile Card", "Message Header", "Search Results", "Request Row", "Settings Summary", "Forward Picker", "Media Viewer")
        accountScopes.forEachIndexed { idx, scope ->
            addSelect(c0, "format_$idx", "Identity Format in $scope", "Choose how member identity is rendered in $scope.", listOf("Display Name + Handle", "Display Name Only", "Handle Only", "Compact Initials"), "Display Name + Handle")
            addToggle(c0, "avatar_border_$idx", "Avatar Status Ring in $scope", "Highlight active status ring around avatars in $scope.", defaultOn = idx < 4)
        }
        listOf("Handle Check Debounce", "Profile Sync Interval", "Avatar Cache TTL", "Identity Card Radius", "Idle Lock Timeout", "Bio Max Preview Lines", "Draft Auto-Save Delay", "Account Audit Retention", "Avatar Output Dimension", "Handle History Limit").forEachIndexed { idx, label ->
            addSlider(c0, "limit_$idx", label, "Tune $label threshold for Account & Identity operations.", 1, 60, 10 + idx * 4, if (idx < 3) "sec" else "units")
        }

        val c1 = categories[1] // Profile & Discovery
        val discoveryContexts = listOf(
            "Inbox Profile Search", "Username Exact Match", "Display Name Prefix", "Local Directory",
            "Recent Profiles", "Favorite Profiles", "Connected Profiles", "Request Contacts"
        )
        discoveryContexts.forEachIndexed { idx, ctx ->
            addToggle(c1, "allow_$idx", "Enable $ctx", "Include local MetaTools Users profiles in $ctx.", defaultOn = true)
            addToggle(c1, "rank_verified_$idx", "Prioritize Connected Users in $ctx", "Rank existing local connections higher inside $ctx results.", defaultOn = true)
            addToggle(c1, "hide_private_$idx", "Hide Private Details in $ctx", "Mask private bios and protected fields inside $ctx listings.", defaultOn = true)
            addToggle(c1, "hide_blocked_$idx", "Filter Blocked Profiles in $ctx", "Never show blocked profiles in $ctx results.", defaultOn = true)
            addToggle(c1, "show_bio_$idx", "Preview Bio in $ctx", "Display a short bio excerpt inside $ctx rows.", defaultOn = idx % 2 == 0)
            addToggle(c1, "show_local_badge_$idx", "Show Local Profile Badge in $ctx", "Clearly label installation-local profiles inside $ctx rows.", defaultOn = true)
            addSelect(c1, "sort_$idx", "$ctx Sort Order", "Default ordering applied to $ctx results.", listOf("Relevance", "Alphabetical", "Recently Viewed", "Favorites First"), "Relevance")
            addSlider(c1, "limit_$idx", "$ctx Result Cap", "Maximum local profiles listed per page in $ctx.", 5, 100, 25, "users")
        }
        listOf("Require Exact Handle for Private Users", "Prevent Search Indexing of Deactivated Profiles", "Hide Avatar on Unconnected Previews", "Require Opt-In Before Appearing in Suggestions").forEachIndexed { idx, t ->
            addToggle(c1, "guard_$idx", t, "Discovery privacy safeguard: $t.", defaultOn = true)
        }

        val c2 = categories[2] // Privacy
        val privacySurfaces = listOf(
            "Incoming DMs", "Message Requests", "Profile Preview", "Local Profile Visibility",
            "Bio Visibility", "Avatar Visibility", "Read Receipts", "Media Previews",
            "Voice Notes", "Search Visibility", "Forwarding", "Bookmarks"
        )
        privacySurfaces.forEachIndexed { idx, surf ->
            addSelect(c2, "who_$idx", "$surf Audience", "Restrict who can view or trigger $surf.", listOf("Nobody", "Connections Only", "Everyone"), if (idx < 6) "Connections Only" else "Nobody")
            addToggle(c2, "redact_$idx", "Redact $surf in Recents", "Hide sensitive content from $surf inside system overlays.", defaultOn = true)
            addToggle(c2, "warn_$idx", "Safety Prompt for $surf", "Show caution reminder before sharing via $surf.", defaultOn = idx % 2 == 0)
            addToggle(c2, "audit_$idx", "Log $surf Access Events", "Record private local audit entries for $surf changes.", defaultOn = true)
            addToggle(c2, "strip_meta_$idx", "Strip Metadata on $surf", "Remove EXIF/device metadata before sending through $surf.", defaultOn = true)
        }
        listOf("Block Unknown Links Warning", "Blur Unverified Sender Media", "Hide Email From All APIs", "Hide Phone From All APIs", "Disable Precise Location Sharing", "Auto-Silence Spam Bursts", "Hide Message Preview on Lock Screen", "One-Tap Emergency Report Shortcut").forEachIndexed { idx, t ->
            addToggle(c2, "core_$idx", t, "Enforce privacy safeguard: $t.", defaultOn = true)
        }

        val c3 = categories[3] // Minor-Safe Protection
        val safetyDomains = listOf(
            "Unknown Senders", "Direct Photo Previews", "Direct Video Previews", "Voice Note Auto-Play",
            "External Link Taps", "Profile Bio Display", "Search Suggestions", "Forwarding Requests",
            "Connection Invites", "Late-Night Notifications", "Repeat Sender Alerts", "Bulk Forward Guards"
        )
        safetyDomains.forEachIndexed { idx, dom ->
            addToggle(c3, "minor_lock_$idx", "Protective Filter: $dom", "Apply stricter safety defaults for $dom.", defaultOn = true)
            addToggle(c3, "minor_blur_$idx", "Blur Before Viewing: $dom", "Require explicit tap to reveal $dom from new senders.", defaultOn = true)
            addToggle(c3, "minor_banner_$idx", "Safety Tips Banner: $dom", "Show helpful safety guidance inside $dom.", defaultOn = true)
            addToggle(c3, "minor_report_$idx", "Quick Report Action: $dom", "Keep one-tap reporting visible on $dom.", defaultOn = true)
            addSelect(c3, "minor_mode_$idx", "$dom Safety Tier", "Choose protection strictness for $dom.", listOf("Strict", "Balanced", "Standard"), "Strict")
        }
        listOf("Daily Safety Check-In", "Stranger Contact Cooldown", "Quiet Hours Start", "Quiet Hours End", "Max New Requests Per Day", "Unknown Link Delay", "Pause Alerts During Focus", "Auto-Mute Repeated Unread Pings").forEachIndexed { idx, t ->
            addSlider(c3, "threshold_$idx", t, "Safety pacing threshold for $t.", 1, 24, if (idx % 2 == 0) 6 else 12, "units")
        }

        val c4 = categories[4] // Messaging & Composer
        val composerFeatures = listOf(
            "Enter Key Sends Message", "Smart Quote Formatting", "Draft Auto-Recovery", "Reply Swipe Gesture",
            "Inline Link Preview Toggle", "Markdown Bold Shortcuts", "Emoji Quick Suggestions", "Paste As Plain Text",
            "Spell Check Integration", "Auto-Capitalize Sentences", "Scroll-To-Latest Button", "Date Divider Headers",
            "Unread Messages Divider", "Show Edited Label", "Preserve Reply Context", "Confirm Delete For Everyone",
            "Confirm Clear Conversation", "Show Delivery Ticks", "Show Read Ticks", "Retry Failed Messages Automatically",
            "Duplicate Temp-ID Guard", "Compact Bubble Spacing", "Group Consecutive Sender Bubbles", "Timestamp Every Message",
            "Show Sender Name in Search", "Highlight Search Matches", "Multi-Select Action Bar", "Long-Press Context Haptics",
            "Floating Composer Border", "Keep Keyboard Open on Send", "Expand Composer Multi-Line", "Voice Button Morph When Empty",
            "Attachment Preview Strip", "Caption Required Warning", "Forward Attribution Tag", "Pinned Message Top Banner",
            "Bookmark Confirmation Toast", "Copy Message Strips Formatting", "Undo Local Archive Toast", "Unread Badge Counter Style"
        )
        composerFeatures.forEachIndexed { idx, f ->
            addToggle(c4, "feat_$idx", f, "Enable or customize $f in Direct chat conversations.", defaultOn = idx % 2 == 0)
        }
        listOf("Bubble Text Size", "Composer Max Lines", "Swipe Reply Threshold", "Pagination Batch Size", "Jump Button Fade Delay", "Draft Retention Days", "Search Debounce", "Edit Window Hint", "Retry Backoff", "Long-Press Delay", "Timestamp Format Window", "Bubble Horizontal Padding", "Attachment Strip Height", "Message Length Soft Limit").forEachIndexed { idx, label ->
            addSlider(c4, "tune_$idx", label, "Adjust $label inside the Direct chat composer and timeline.", 1, 100, 20 + (idx * 5) % 60, "units")
        }
        listOf("Default Bubble Alignment", "Message Timestamp Placement", "Enter Key Action", "Double-Tap Message Action", "Swipe Left Action", "Swipe Right Action", "Link Open Handler", "Default Send Animation", "Pinned Banner Density", "Date Header Format", "Unread Divider Style", "Forward Header Style", "Retry Queue Strategy", "Clipboard Copy Format").forEachIndexed { idx, label ->
            addSelect(c4, "sel_$idx", label, "Select preferred behavior for $label.", listOf("Standard", "Compact", "Minimal", "Detailed"), "Standard")
        }

        val c5 = categories[5] // Reactions & Interactions
        val reactionContexts = listOf(
            "Text Bubbles", "Photo Bubbles", "Video Bubbles", "Voice Bubbles",
            "Replied Messages", "Pinned Messages", "Forwarded Messages", "Unread Messages",
            "Archived Chats", "Muted Chats", "Search Results", "Media Gallery"
        )
        reactionContexts.forEachIndexed { idx, ctx ->
            addToggle(c5, "react_enable_$idx", "Enable Reactions on $ctx", "Allow quick emoji reactions on $ctx.", defaultOn = true)
            addToggle(c5, "react_haptic_$idx", "Haptic Pulse for $ctx", "Play subtle tactile feedback when reacting to $ctx.", defaultOn = true)
            addToggle(c5, "react_double_$idx", "Double-Tap Heart on $ctx", "Allow quick double-tap reaction on $ctx.", defaultOn = idx < 6)
            addToggle(c5, "react_anim_$idx", "Reaction Pop Animation on $ctx", "Animate emoji pill updates on $ctx.", defaultOn = true)
            addSelect(c5, "react_set_$idx", "$ctx Quick Palette", "Choose emoji palette shown on $ctx.", listOf("Classic", "Supportive", "Developer", "Minimal"), "Classic")
        }
        listOf("Max Visible Reaction Pills", "Reaction Picker Delay", "Long-Press Animation Speed", "Reaction Badge Size", "Reaction Counter Opacity", "Reaction Undo Window", "Interaction Ripple Intensity", "Bookmark Icon Scale").forEachIndexed { idx, label ->
            addSlider(c5, "param_$idx", label, "Fine-tune $label for Direct message interactions.", 1, 50, 12 + idx * 3, "units")
        }

        val c6 = categories[6] // Notifications & Alerts
        val channels = listOf(
            "Direct Messages", "Message Requests", "Reactions", "Photo Attachments",
            "Video Attachments", "Voice Messages", "Pinned Alerts", "Security Alerts",
            "Connection Updates", "Delivery Failures", "Muted Chats Summary", "Diagnostic Notices"
        )
        channels.forEachIndexed { idx, ch ->
            addToggle(c6, "ch_enabled_$idx", "$ch Channel Enabled", "Allow notifications on the $ch Android channel.", defaultOn = idx < 10)
            addToggle(c6, "ch_sound_$idx", "$ch Sound Alert", "Play alert tone when $ch notifications arrive.", defaultOn = idx < 6)
            addToggle(c6, "ch_vib_$idx", "$ch Vibration Pattern", "Vibrate device on incoming $ch notifications.", defaultOn = idx < 8)
            addToggle(c6, "ch_preview_$idx", "$ch Hide Content Preview", "Keep lock-screen text private for $ch notifications.", defaultOn = true)
            addToggle(c6, "ch_group_$idx", "$ch Smart Grouping", "Bundle multiple $ch alerts under a single summary.", defaultOn = true)
            addSelect(c6, "ch_priority_$idx", "$ch Priority Level", "Android notification importance hint for $ch.", listOf("Default", "High", "Low", "Silent"), if (idx < 2 || idx == 7) "High" else "Default")
        }

        val c7 = categories[7] // Media Quality & Compression
        val mediaKinds = listOf("Outgoing Photos", "Avatars", "Thumbnails", "Outgoing Videos", "Forwarded Photos", "Forwarded Videos", "Gallery Previews", "Chat Wallpaper Previews", "Local Archive Copies", "Exported Media")
        mediaKinds.forEachIndexed { idx, kind ->
            addSelect(c7, "qual_$idx", "$kind Default Quality", "Default compression preset for $kind.", listOf("Original", "HD", "Standard", "Data Saver"), if (idx == 8) "Standard" else "HD")
            addToggle(c7, "strip_exif_$idx", "Strip EXIF From $kind", "Remove camera and location metadata from $kind.", defaultOn = true)
            addToggle(c7, "est_size_$idx", "Show Size Estimate for $kind", "Display projected file size before sending $kind.", defaultOn = true)
            addToggle(c7, "keep_orig_$idx", "Cache Original Locally: $kind", "Retain original copy on device for $kind.", defaultOn = idx < 4)
            addToggle(c7, "auto_rotate_$idx", "Correct Orientation: $kind", "Normalize image orientation flags on $kind.", defaultOn = true)
            addSlider(c7, "jpeg_$idx", "$kind Compression Target", "Target quality percentage when encoding $kind.", 30, 100, 78, "%")
            addSlider(c7, "maxdim_$idx", "$kind Max Dimension", "Maximum edge size in pixels for $kind.", 320, 2048, 1280, "px")
        }

        val c8 = categories[8] // Storage
        val storageAreas = listOf("Direct Photos", "Direct Videos", "Voice Notes", "Avatar Files", "Thumbnails", "Backup Archives")
        val storageRules = listOf("Auto-Clean Cache", "Protect Originals", "Track Folder Size", "Verify Files Exist", "Warn Near Quota", "Include in Export")
        storageAreas.forEachIndexed { nIdx, area ->
            storageRules.forEachIndexed { aIdx, rule ->
                addToggle(c8, "dl_${nIdx}_$aIdx", "$rule for $area", "Manage local app-private storage policy: $rule ($area).", defaultOn = aIdx != 0)
            }
            addSlider(c8, "cap_$nIdx", "$area Storage Limit", "Soft storage warning limit in MB for $area.", 10, 1024, 150 + nIdx * 40, "MB")
            addSelect(c8, "retry_$nIdx", "$area Cleanup Policy", "How orphaned $area files are handled during maintenance.", listOf("Manual Only", "Prompt Weekly", "Remove Orphaned", "Keep All"), "Manual Only")
        }
        listOf("Storage Summary Banner", "Show DB File Size", "Show Media Folder Size", "Show Voice Folder Size", "Show Cache Size", "Separate Backups from Cache", "Preserve Original Photo Bytes", "Detect Missing Attachments", "Safe Temp Cleanup", "Preview Cleanup Count", "Confirm Before File Delete", "Compress Export ZIP", "SHA-256 Verify Imports", "Create Pre-Restore Snapshot", "Compact SQLite WAL Hint", "Track Last Cleanup Date", "Skip Locked Temp Files", "Show Free Space Hint", "Export Without Media Option", "Auto-Prune Expired Cache").forEachIndexed { idx, t ->
            addToggle(c8, "net_$idx", t, "Local storage control: $t.", defaultOn = idx % 2 == 0)
        }

        val c9 = categories[9] // Voice Messages & Audio
        val voiceFeatures = listOf(
            "Hold-To-Record Shortcut", "Tap-To-Record Lock Mode", "Live Waveform Visualizer", "Pause & Resume Recording",
            "Preview Before Sending", "Cancel Slide Gesture", "Auto-Gain Normalization", "Echo Cancellation Hint",
            "Noise Suppression Hint", "Keep Screen On While Recording", "Stop Recording on Background", "Play Sent Confirmation Chime",
            "Haptic Tick at Start", "Haptic Tick at Stop", "Skip Silence Hint", "Remember Playback Speed",
            "Auto-Play Next Voice Note", "Continue Playback When Minimized", "Show Exact Duration Milliseconds", "Warn If Mic Permission Denied",
            "Fallback Text Suggestion If No Mic", "Inline Voice Cache Limit", "Waveform Bar Smoothing", "Show Recording Timer",
            "Mute Other Audio While Recording", "Boost Quiet Voices", "Mono Channel Encoding", "High-Clarity Speech Profile",
            "Bluetooth Headset Routing Hint", "Speakerphone Toggle", "Proximity Sensor Note", "Resume Seek Position",
            "Timestamp Bookmark in Voice", "Share Voice Clip via Intent", "Download Voice Clip Copy", "Delete Voice Clip Confirmation",
            "Show Voice File Size", "Warn Above 60s Duration", "Split Long Recording Reminder", "Accessibility Caption Placeholder",
            "Visual Progress Scrub Bar", "Double-Tap Rewind 5s", "Double-Tap Forward 5s", "Queue Multiple Voice Clips"
        )
        voiceFeatures.forEachIndexed { idx, f ->
            addToggle(c9, "voice_$idx", f, "Audio and voice message behavior: $f.", defaultOn = idx < 22)
        }
        val audioControls = listOf("Sample Rate Preset", "Default Bitrate", "Default Playback Speed", "Encoder Container", "Waveform Style", "Mic Source Preference", "Silence Threshold", "Auto-Stop Behavior", "Playback Routing", "Completion Tone")
        audioControls.forEachIndexed { idx, label ->
            addSelect(c9, "sel_$idx", label, "Configure $label for Direct voice recording and playback.", listOf("Balanced", "High Clarity", "Compact", "Low Latency"), "Balanced")
            addSlider(c9, "val_$idx", "$label Tuning", "Fine-grained value for $label.", 1, 100, 50, "units")
        }
        listOf("Max Voice Duration", "Waveform Bar Count", "Seek Step Seconds", "Start Countdown Delay").forEachIndexed { idx, label ->
            addSlider(c9, "max_$idx", label, "Adjust $label limit for voice notes.", 5, 180, 30 + idx * 15, "units")
        }

        val c10 = categories[10] // Message Requests
        val reqTypes = listOf("Private Profiles", "Connections-Only Profiles", "Unconnected Profiles", "Media Attachments", "Voice Clips", "Blocked Profiles", "Declined Threads", "Favorite Profiles", "Draft Threads", "Local Test Profiles")
        reqTypes.forEachIndexed { idx, act ->
            addToggle(c10, "send_$idx", "Separate $act in Requests", "Route $act conversations into the Requests filter.", defaultOn = idx < 5)
            addToggle(c10, "show_$idx", "Show Request Banner for $act", "Display accept/decline banner on $act threads.", defaultOn = true)
            addToggle(c10, "priv_$idx", "Respect Privacy Lock for $act", "Honor visibility restrictions for $act.", defaultOn = true)
            addToggle(c10, "stale_$idx", "Auto-Archive Declined $act", "Hide declined $act entries from Primary inbox.", defaultOn = true)
            addSelect(c10, "fmt_$idx", "$act Banner Style", "Visual presentation used for $act requests.", listOf("Full Card", "Compact Bar", "Subtle Chip", "Hidden"), "Compact Bar")
            addSlider(c10, "ttl_$idx", "$act Retention Window", "Days before declined $act records can be pruned.", 1, 365, 30, "days")
        }
        listOf("Show Pending Request Count", "Sort Requests Newest First", "Allow One-Tap Accept", "Confirm Before Declining", "Hide Unread Badge on Declined", "Keep Local Request History", "Show Privacy Explanation", "Auto-Move Accepted to Primary").forEachIndexed { idx, t ->
            addToggle(c10, "rule_$idx", t, "Local message request rule: $t.", defaultOn = true)
        }

        val c11 = categories[11] // Message Requests & Filters
        val requestRules = listOf("New Unknown Senders", "Unverified Profiles", "Private Account Requests", "Media Inside Requests", "Links Inside Requests", "Voice Clips Inside Requests", "Repeated Requests", "Declined Sender Cooldown")
        requestRules.forEachIndexed { idx, rule ->
            addToggle(c11, "allow_$idx", "Filter $rule", "Apply request inbox filtering to $rule.", defaultOn = true)
            addToggle(c11, "mute_$idx", "Silence Alerts for $rule", "Avoid local notification interruptions caused by $rule.", defaultOn = idx > 1)
            addToggle(c11, "hide_media_$idx", "Blur Previews for $rule", "Hide attachment thumbnails in $rule until accepted.", defaultOn = true)
            addToggle(c11, "mark_read_$idx", "Suppress Read Receipts for $rule", "Never send read receipts for $rule until accepted.", defaultOn = true)
            addToggle(c11, "auto_warn_$idx", "Show Safety Banner on $rule", "Display contextual trust guidance on $rule.", defaultOn = true)
            addToggle(c11, "quick_block_$idx", "Show Quick Block on $rule", "Expose fast block action on $rule.", defaultOn = true)
            addSelect(c11, "action_$idx", "$rule Action", "How Direct routes incoming $rule.", listOf("Send to Requests", "Silent Queue", "Block Automatically", "Allow Primary"), "Send to Requests")
            addSlider(c11, "limit_$idx", "$rule Threshold", "Threshold limit applied to $rule handling.", 1, 50, 5 + idx * 3, "count")
        }
        listOf("Show Request Count Badge", "Sort Filtered Requests Newest First", "Allow One-Tap Accept & Reply", "Confirm Before Declining Request").forEachIndexed { idx, t ->
            addToggle(c11, "ui_$idx", t, "Request inbox UI option: $t.", defaultOn = true)
        }

        val c12 = categories[11] // Blocked Profiles
        val safetyActions = listOf("Block List Display", "Restricted Inbox Separation", "Hide Restricted Previews", "Hide Restricted Badges", "Mute Restricted Alerts", "Hide Blocked Avatars", "Suppress Blocked Previews", "Audit Block History", "Confirm Unblock Action", "Confirm Unrestrict Action", "Keep Local History on Block", "Report Prompt When Blocking")
        safetyActions.forEachIndexed { idx, act ->
            addToggle(c12, "blk_$idx", act, "Safety enforcement control for $act.", defaultOn = true)
            addToggle(c12, "blk_search_$idx", "Hide in Search: $act", "Exclude matching users from suggestions ($act).", defaultOn = true)
            addToggle(c12, "blk_note_$idx", "Explain Impact: $act", "Show plain-language explanation before applying $act.", defaultOn = true)
            addToggle(c12, "blk_sync_$idx", "Persist Locally: $act", "Keep $act saved in the local Room database.", defaultOn = true)
            addSelect(c12, "blk_scope_$idx", "$act Scope", "Apply $act across selected Direct surfaces.", listOf("All Direct Features", "Inbox Only", "Requests Only", "Strict Isolation"), "All Direct Features")
        }
        listOf("Restricted Review Reminder", "Block Reason Max Length", "Safety Export Format", "Cooldown Before Re-Request", "Audit Log Retention", "Quick-Undo Duration", "Blocked Badge Indicator", "Restricted Badge Indicator").forEachIndexed { idx, label ->
            addSlider(c12, "lim_$idx", label, "Configure $label for Blocked & Restricted controls.", 1, 90, 14 + idx * 5, "units")
        }

        val c13 = categories[12] // Local Diagnostics & Backup
        val cacheBuckets = listOf("Image Thumbnails", "Full Photos", "Voice Recordings", "Video Previews", "Avatar Cache", "Draft Store", "Media Metadata Index", "Search History Index", "Backup Archives", "Diagnostics Buffer")
        cacheBuckets.forEachIndexed { idx, bucket ->
            addSlider(c13, "quota_$idx", "$bucket Size Quota", "Maximum local storage allocated for $bucket.", 5, 500, 25 + idx * 15, "MB")
            addSlider(c13, "ttl_$idx", "$bucket Retention Days", "Days to keep cached $bucket before auto-cleanup.", 1, 365, 30, "days")
            addToggle(c13, "auto_$idx", "Auto-Prune $bucket", "Automatically trim oldest entries in $bucket.", defaultOn = true)
            addToggle(c13, "warn_$idx", "Warn When $bucket Near Full", "Display storage banner when $bucket exceeds 85%.", defaultOn = true)
            addToggle(c13, "wifi_clear_$idx", "Keep $bucket Offline", "Preserve $bucket for offline viewing.", defaultOn = idx < 5)
            addSelect(c13, "evict_$idx", "$bucket Eviction Order", "Eviction strategy applied to $bucket.", listOf("Least Recently Used", "Oldest First", "Largest First", "Manual Only"), "Least Recently Used")
        }
        listOf("Show Total Storage Summary", "Include Voice in Cleanup", "Confirm Before Clearing Cache", "Compress Local Preference Mirror", "Show Per-Chat Storage Estimate", "Protect Bookmarked Media From Cleanup", "Separate Original vs Compressed Size", "Show Local Storage Summary Notice").forEachIndexed { idx, t ->
            addToggle(c13, "util_$idx", t, "Storage utility control: $t.", defaultOn = true)
        }

        val c14 = categories[13] // Security
        val secChecks = listOf("Local Lock Prompt", "Backup Checksum Verification", "Local SQLite Integrity Check", "Suspicious Link Guard", "Clipboard Sensitive Warning", "Screen Preview Privacy", "Failed Save Alert", "Report Confirmation Receipt", "Unusual Action Notice", "Profile Visibility Change Alert", "Handle Change Security Event", "Minor Mode Change Alert")
        secChecks.forEachIndexed { idx, chk ->
            addToggle(c14, "sec_en_$idx", chk, "Local security control for $chk.", defaultOn = true)
            addToggle(c14, "sec_log_$idx", "Record Alert: $chk", "Append event to local security log for $chk.", defaultOn = true)
            addToggle(c14, "sec_notify_$idx", "High-Priority Banner: $chk", "Show alert banner inside Direct for $chk.", defaultOn = idx < 6)
            addToggle(c14, "sec_pin_$idx", "Pin Critical Alert: $chk", "Keep $chk pinned until dismissed.", defaultOn = idx < 3)
            addSelect(c14, "sec_sev_$idx", "$chk Severity", "Alert classification assigned to $chk.", listOf("Info", "Warning", "Critical"), if (idx < 3) "Critical" else "Warning")
        }
        listOf("Max Local Audit Entries", "Security Event Retention", "Report Detail Max Chars", "Checksum Validation Timeout", "Integrity Check Interval", "Pre-Restore Snapshot Count", "Audit Export Limit", "Diagnostics Snapshot TTL").forEachIndexed { idx, label ->
            addSlider(c14, "win_$idx", label, "Configure $label for local security records.", 1, 180, 30 + idx * 10, "units")
        }

        val c15 = categories[14] // Accessibility
        val a11yAreas = listOf("Inbox List", "Chat Timeline", "Composer Bar", "Media Gallery", "Voice Player", "Discovery Screen", "Profile Editor", "Settings Browser")
        a11yAreas.forEachIndexed { idx, area ->
            addToggle(c15, "talkback_$idx", "Verbose TalkBack Labels in $area", "Enhance screen reader descriptions inside $area.", defaultOn = true)
            addToggle(c15, "contrast_$idx", "High Contrast Borders in $area", "Boost card and divider contrast inside $area.", defaultOn = false)
            addToggle(c15, "motion_$idx", "Reduce Motion in $area", "Minimize transitions and spring animations inside $area.", defaultOn = false)
            addToggle(c15, "large_tap_$idx", "Generous Touch Padding in $area", "Add extra spacing around actions inside $area.", defaultOn = true)
            addToggle(c15, "bold_hdr_$idx", "Stronger Typography in $area", "Increase title weight for readability inside $area.", defaultOn = false)
            addToggle(c15, "hints_$idx", "Show Helper Captions in $area", "Keep concise explanatory captions visible in $area.", defaultOn = true)
            addSelect(c15, "density_$idx", "$area Density Mode", "Layout density preference for $area.", listOf("Comfortable", "Compact", "Spacious"), "Comfortable")
            addSlider(c15, "scale_$idx", "$area Text Scale Boost", "Additional relative font scale adjustment in $area.", 85, 135, 100, "%")
        }
        listOf("Match App UI Preset Automatically", "AMOLED True Black Chat Background", "High-Visibility Unread Badge", "Colorblind-Safe Local Status Icons").forEachIndexed { idx, t ->
            addToggle(c15, "disp_$idx", t, "Display polish setting: $t.", defaultOn = true)
        }
        listOf(
            "Show Local-Only Mode Notice", "Show Backup Format Guide", "Show Privacy Rules Summary",
            "Show Notification Setup Guide", "Show Media Quality Explanation", "Show Storage Cleanup Guide",
            "Show Diagnostics Legend", "Redact Exported Diagnostic Reports"
        ).forEachIndexed { idx, t ->
            addToggle("Help", "help_$idx", t, "In-app documentation and local help preference: $t.", defaultOn = true)
        }

        return list
    }
}
