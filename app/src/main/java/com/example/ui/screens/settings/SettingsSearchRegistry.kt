package com.example.ui.screens.settings

import com.example.data.ui.UiPreferencesRepository
import com.example.model.GovernedSettingDescriptor
import java.util.Locale

data class SettingsGroupMeta(
    val id: String,
    val title: String,
    val description: String,
    val isProtected: Boolean = false
)

/**
 * Single searchable registry covering all 18 logical Telegram-inspired Settings sections
 * and every governed setting entry inside MetaTools.
 */
object SettingsSearchRegistry {

    val allGroups: List<SettingsGroupMeta> = listOf(
        SettingsGroupMeta("appearance", "Appearance", "Primary theme variants & surface style", isProtected = true),
        SettingsGroupMeta("themes", "Themes", "Advanced 500+ theme studio & UI presets"),
        SettingsGroupMeta("interface", "Interface Customization", "Density, corner radius, text & icon scale"),
        SettingsGroupMeta("iconography", "Iconography", "Solar Bold secondary icons & category icon rules"),
        SettingsGroupMeta("navigation", "Navigation", "Tools layout mode & Home dashboard sections"),
        SettingsGroupMeta("tools_management", "Tools Management", "Enable or disable tools without deleting data"),
        SettingsGroupMeta("categories_management", "Categories Management", "Control Flags, Tools, PDF & File categories"),
        SettingsGroupMeta("file_manager_prefs", "File Manager Preferences", "Overflow menu behavior & browsing preferences"),
        SettingsGroupMeta("pdf_prefs", "PDF & Documents Preferences", "Document suite visibility & defaults"),
        SettingsGroupMeta("json_prefs", "JSON Viewer Preferences", "JSON Viewer Pro & developer formatting"),
        SettingsGroupMeta("backup_prefs", "Backup Preferences", "Active mapping, restore & merge tools"),
        SettingsGroupMeta("notifications", "Notifications", "Backup completion & release update alerts"),
        SettingsGroupMeta("privacy_security", "Privacy & Security", "Local profiles, previews & controls", isProtected = true),
        SettingsGroupMeta("storage_cache", "Storage & Cache", "Search history & storage inspection"),
        SettingsGroupMeta("performance", "Performance", "Diagnostics & animation intensity"),
        SettingsGroupMeta("accessibility", "Accessibility", "Touch feedback, text scale & reduced motion"),
        SettingsGroupMeta("advanced", "Advanced Settings", "Settings visibility & independent recovery actions"),
        SettingsGroupMeta("about", "About MetaTools", "Version info & protected icon preservation", isProtected = true)
    )

    val allSettings: List<GovernedSettingDescriptor> = listOf(
        // 1. Appearance
        desc("theme_variants", "appearance", "Appearance", "Theme Variant", "Switch between Default Dark, Light, and AMOLED"),
        desc("themes_appearance", "appearance", "Appearance", "Themes & Appearance Studio", "Full colors, typography, backgrounds & 500+ tweaks"),

        // 2. Themes
        desc("app_ui_preset", "themes", "Themes", "App UI Preset", "Switch between MetaTools built-in visual presets"),
        desc("display_preferences", "themes", "Themes", "Layout & Surface Controls", "Adjust spacing, card borders & shadows"),

        // 3. Interface Customization
        desc("card_density", "interface", "Interface Customization", "Card & Row Density", "Compact, Standard, or Comfortable spacing"),
        desc("corner_preset", "interface", "Interface Customization", "Corner Radius Preset", "Subtle (12dp), Telegram (16dp), or Rounded (20dp)"),
        desc("personalization_studio", "interface", "Interface Customization", "Interface Personalization", "Customize density, corners, scales & Home sections"),

        // 4. Iconography
        desc("show_category_icons", "iconography", "Iconography", "Show Category Icons", "Display Solar Bold icons beside category titles"),
        desc("icon_scale", "iconography", "Iconography", "Icon Scale", "Adjust size of secondary Solar Bold icons"),
        desc("protected_icons_info", "iconography", "Iconography", "Protected Primary Icons", "Search, Direct, Settings, Files, Home, Flags, Tools & Profile remain preserved"),

        // 5. Navigation
        desc("tool_list_layout", "navigation", "Navigation", "Tools Layout Mode", "Grouped List or Compact Grid layout"),
        desc("home_sections", "navigation", "Navigation", "Home Dashboard Sections", "Toggle stats, quick actions, recent tools & activity"),

        // 6. Tools Management
        desc("tools_management", "tools_management", "Tools Management", "Tools Management", "Enable or disable individual tools non-destructively"),

        // 7. Categories Management
        desc("categories_management", "categories_management", "Categories Management", "Categories Management", "Show, hide, or sort Flags, Tools & PDF categories"),
        desc("category_sort_alpha", "categories_management", "Categories Management", "Sort Categories Alphabetically", "Order categories A–Z across supported lists"),

        // 8. File Manager Preferences
        desc("fm_popup_hint", "file_manager_prefs", "File Manager Preferences", "Compact Overflow Menus", "Keep File Manager popups compact & scrollable"),

        // 9. PDF & Documents Preferences
        desc("pdf_categories_link", "pdf_prefs", "PDF & Documents Preferences", "PDF Categories & Visibility", "Manage PDF tool groups and shortcuts"),

        // 10. JSON Viewer Preferences
        desc("json_viewer_link", "json_prefs", "JSON Viewer Preferences", "JSON Tools Visibility", "Manage JSON Viewer Pro & XML utilities"),

        // 11. Backup Preferences
        desc("manage_mapping_source", "backup_prefs", "Backup Preferences", "Manage Mapping Source", "Switch or import a custom mapping file"),
        desc("restore_builtin_mapping", "backup_prefs", "Backup Preferences", "Restore Built-in Mapping", "Revert to default Askxtylishh.json mapping"),
        desc("merge_mapping", "backup_prefs", "Backup Preferences", "Merge Mapping", "Safely merge an incoming mapping file"),

        // 12. Notifications
        desc("notif_backup_alerts", "notifications", "Notifications", "Backup Alerts", "Notify when backup exports or merges complete"),
        desc("notif_update_alerts", "notifications", "Notifications", "Update & Release Alerts", "Show alerts for mapping & changelog updates"),

        // 13. Privacy & Security
        desc("metatools_users", "privacy_security", "Privacy & Security", "MetaTools Users", "Local Direct profiles, discovery & privacy controls"),
        desc("privacy_hide_previews", "privacy_security", "Privacy & Security", "Hide Previews in Recents", "Reduce sensitive content exposure in quick previews"),
        desc("storage_permissions", "privacy_security", "Privacy & Security", "Storage & Access Info", "Inspect local storage permissions & app files"),

        // 14. Storage & Cache
        desc("clear_search_history", "storage_cache", "Storage & Cache", "Clear Search History", "Remove saved recent search queries"),

        // 15. Performance
        desc("performance_diagnostics", "performance", "Performance", "Performance Diagnostics", "Heap usage, cache metrics & stage timings"),
        desc("animation_intensity", "performance", "Performance", "Animation Intensity", "Off, Reduced, or Standard UI motion"),

        // 16. Accessibility
        desc("haptic_feedback", "accessibility", "Accessibility", "Haptic Feedback", "Subtle touch feedback for primary actions"),
        desc("text_scale", "accessibility", "Accessibility", "Text Scale", "Adjust global MetaTools UI font scaling"),

        // 17. Advanced Settings
        desc("settings_management", "advanced", "Advanced Settings", "Settings Management", "Show or hide optional settings and groups"),
        desc("recovery_appearance", "advanced", "Advanced Settings", "Restore Default Appearance", "Reset theme, density, corners & scales only"),
        desc("recovery_tools", "advanced", "Advanced Settings", "Restore Default Tool Visibility", "Re-enable all hidden or disabled tools"),
        desc("recovery_settings", "advanced", "Advanced Settings", "Restore Default Settings Visibility", "Unhide all optional settings and groups"),
        desc("recovery_categories", "advanced", "Advanced Settings", "Restore Default Category Visibility", "Show all hidden Flags, Tools & PDF categories"),

        // 18. About MetaTools
        desc("about_metatools", "about", "About MetaTools", "About MetaTools", "App version, developer credit & design system info")
    )

    private fun desc(
        id: String,
        groupId: String,
        groupTitle: String,
        title: String,
        description: String
    ) = GovernedSettingDescriptor(
        id = id,
        groupId = groupId,
        groupTitle = groupTitle,
        title = title,
        description = description,
        isProtected = id in UiPreferencesRepository.PROTECTED_SETTING_IDS
    )

    fun search(query: String): List<GovernedSettingDescriptor> {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return allSettings
        return allSettings.filter { s ->
            s.title.lowercase(Locale.ROOT).contains(q) ||
                s.description.lowercase(Locale.ROOT).contains(q) ||
                s.groupTitle.lowercase(Locale.ROOT).contains(q) ||
                s.id.lowercase(Locale.ROOT).contains(q)
        }
    }

    fun optionalSettingIds(): List<String> =
        allSettings.filterNot { it.isProtected }.map { it.id }

    fun optionalGroupIds(): List<String> =
        allGroups.filterNot { it.isProtected }.map { it.id }
}
