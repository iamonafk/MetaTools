package com.example.data.tools

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.ManageSearch
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.filled.TextSnippet
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Difference
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Schema
import androidx.compose.material.icons.filled.ScreenLockPortrait
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SettingsApplications
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.ViewQuilt
import androidx.compose.material.icons.filled.Workspaces
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.model.AdvancedToolCategory
import com.example.model.AdvancedToolId

object AdvancedToolCatalog {
    val allTools: List<AdvancedToolId> = AdvancedToolId.entries

    val allCategories: List<AdvancedToolCategory> = AdvancedToolCategory.entries

    fun toolsInCategory(category: AdvancedToolCategory): List<AdvancedToolId> =
        allTools.filter { it.category == category }

    fun categoryIcon(category: AdvancedToolCategory): ImageVector = when (category) {
        AdvancedToolCategory.METACONFIG_FLAGS -> Icons.Default.Tune
        AdvancedToolCategory.BACKUP_FILES -> Icons.Default.Backup
        AdvancedToolCategory.JSON_DEV -> Icons.Default.DataObject
        AdvancedToolCategory.INSTAGRAM_RESEARCH -> Icons.Default.TrackChanges
        AdvancedToolCategory.PRODUCTIVITY -> Icons.Default.Workspaces
        AdvancedToolCategory.ANDROID_SYSTEM -> Icons.Default.Android
        AdvancedToolCategory.DIRECT_METATOOLS -> Icons.Default.Hub
    }

    fun toolIcon(id: AdvancedToolId): ImageVector = when (id) {
        AdvancedToolId.METACONFIG_EDITOR -> Icons.Default.Edit
        AdvancedToolId.FLAG_DIFF_VIEWER -> Icons.AutoMirrored.Filled.CompareArrows
        AdvancedToolId.UNIVERSAL_FLAG_EXPLORER -> Icons.AutoMirrored.Filled.ManageSearch
        AdvancedToolId.FLAG_DEPENDENCY_ANALYZER -> Icons.Default.AccountTree
        AdvancedToolId.FLAG_PRESET_MANAGER -> Icons.Default.Layers

        AdvancedToolId.BACKUP_ORGANIZER -> Icons.Default.FolderSpecial
        AdvancedToolId.BACKUP_INTEGRITY_CHECKER -> Icons.Default.Verified
        AdvancedToolId.BACKUP_METADATA_EDITOR -> Icons.Default.EditNote
        AdvancedToolId.BINARY_FILE_INSPECTOR -> Icons.Default.Memory
        AdvancedToolId.DUPLICATE_FILE_FINDER -> Icons.Default.FileCopy

        AdvancedToolId.JSON_VIEWER_PRO -> com.example.ui.icons.SolarBoldIcons.CodeBrackets
        AdvancedToolId.JSON_FORMATTER -> Icons.Default.AutoFixHigh
        AdvancedToolId.JSON_PATH_FINDER -> Icons.AutoMirrored.Filled.ManageSearch
        AdvancedToolId.JSON_SCHEMA_GENERATOR -> Icons.Default.Schema
        AdvancedToolId.JSON_VALIDATOR_PRO -> Icons.Default.Rule
        AdvancedToolId.JSON_TREE_VIEWER -> Icons.Default.AccountTree
        AdvancedToolId.JSON_COMPARE -> Icons.Default.Difference
        AdvancedToolId.XML_VIEWER -> Icons.Default.Code
        AdvancedToolId.XML_TO_JSON -> Icons.Default.SwapHoriz
        AdvancedToolId.BASE64_TOOL -> Icons.Default.Transform
        AdvancedToolId.HASH_GENERATOR -> Icons.Default.Fingerprint

        AdvancedToolId.IG_VERSION_TRACKER -> Icons.Default.NewReleases
        AdvancedToolId.IG_FEATURE_TRACKER -> Icons.Default.TrackChanges
        AdvancedToolId.METACONFIG_HISTORY -> Icons.Default.History
        AdvancedToolId.FEATURE_NOTES_MANAGER -> Icons.AutoMirrored.Filled.NoteAdd
        AdvancedToolId.IG_BUILD_COMPARATOR -> Icons.AutoMirrored.Filled.CompareArrows
        AdvancedToolId.FLAG_CATEGORY_ANALYZER -> Icons.Default.BarChart
        AdvancedToolId.SUBFLAG_CODE_FINDER -> Icons.AutoMirrored.Filled.FormatListBulleted
        AdvancedToolId.FLAG_NAME_GENERATOR -> Icons.Default.AutoAwesome
        AdvancedToolId.FEATURE_CHANGELOG_MAKER -> Icons.Default.Description
        AdvancedToolId.FLAG_COLLECTION_MANAGER -> Icons.Default.Bookmark

        AdvancedToolId.CLIPBOARD_MANAGER -> Icons.Default.ContentPaste
        AdvancedToolId.TEXT_DIFF -> Icons.Default.Difference
        AdvancedToolId.MARKDOWN_EDITOR -> Icons.Default.Description
        AdvancedToolId.NOTES_MANAGER -> Icons.AutoMirrored.Filled.TextSnippet
        AdvancedToolId.SNIPPET_MANAGER -> Icons.Default.Code
        AdvancedToolId.REGEX_TESTER -> Icons.Default.Rule
        AdvancedToolId.TIMESTAMP_CONVERTER -> Icons.Default.History
        AdvancedToolId.COLOR_CODE_CONVERTER -> Icons.Default.ColorLens
        AdvancedToolId.UNIT_CONVERTER -> Icons.Default.SwapHoriz
        AdvancedToolId.QR_CODE_GENERATOR -> Icons.Default.QrCode2

        AdvancedToolId.APK_INFO_VIEWER -> Icons.Default.Apps
        AdvancedToolId.APP_PERMISSION_VIEWER -> Icons.Default.Security
        AdvancedToolId.DEVICE_INFORMATION -> Icons.Default.PhoneAndroid
        AdvancedToolId.SCREEN_INFORMATION -> Icons.Default.ScreenLockPortrait
        AdvancedToolId.FONT_INSPECTOR -> Icons.Default.FontDownload
        AdvancedToolId.RESOURCE_EXPLORER -> Icons.Default.Archive
        AdvancedToolId.LAYOUT_PREVIEWER -> Icons.Default.ViewQuilt
        AdvancedToolId.THEME_TESTER -> Icons.Default.Palette
        AdvancedToolId.ANIMATION_TESTER -> Icons.Default.Animation
        AdvancedToolId.STORAGE_ANALYZER -> Icons.Default.Storage

        AdvancedToolId.DIRECT_PROFILE_MANAGER -> Icons.Default.ManageAccounts
        AdvancedToolId.CHAT_EXPORTER -> Icons.Default.Description
        AdvancedToolId.CHAT_BACKUP_MANAGER -> Icons.Default.Backup
        AdvancedToolId.MEDIA_ORGANIZER -> Icons.Default.PermMedia
        AdvancedToolId.NOTIFICATION_TESTER -> Icons.Default.NotificationsActive
        AdvancedToolId.PROFILE_QR_GENERATOR -> Icons.Default.QrCodeScanner
        AdvancedToolId.APP_ACTIVITY_HISTORY -> Icons.Default.History
        AdvancedToolId.THEME_PRESET_MANAGER -> Icons.Default.Palette
        AdvancedToolId.CUSTOM_DASHBOARD_BUILDER -> Icons.Default.Dashboard
        AdvancedToolId.APP_CONFIGURATION_INSPECTOR -> Icons.Default.SettingsApplications
    }
}
