package com.example.ui.screens.tools

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.filemanager.MetaToolsFileRouter
import com.example.model.AdvancedToolId
import com.example.model.FmCrossToolAction
import com.example.ui.screens.jsonviewer.JsonViewerScreen
import com.example.ui.screens.qr.AdvancedQrGeneratorScreen
import com.example.viewmodel.ActiveToolTab
import com.example.viewmodel.MetaToolsViewModel

@Composable
fun AdvancedToolsRouter(
    toolId: AdvancedToolId,
    metaToolsViewModel: MetaToolsViewModel,
    onBack: () -> Unit,
    onOpenQrScanner: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    when (toolId) {
        // 1. MetaConfig & Flags Tools (5)
        AdvancedToolId.METACONFIG_EDITOR -> MetaConfigEditorScreen(toolId, metaToolsViewModel, onBack, modifier)
        AdvancedToolId.FLAG_DIFF_VIEWER -> FlagDiffViewerScreen(toolId, onBack, modifier)
        AdvancedToolId.UNIVERSAL_FLAG_EXPLORER -> UniversalFlagExplorerScreen(toolId, metaToolsViewModel, onBack, modifier)
        AdvancedToolId.FLAG_DEPENDENCY_ANALYZER -> FlagDependencyAnalyzerScreen(toolId, metaToolsViewModel, onBack, modifier)
        AdvancedToolId.FLAG_PRESET_MANAGER -> FlagPresetManagerScreen(toolId, onBack, modifier)

        // 2. Backup & File Management Tools (5)
        AdvancedToolId.BACKUP_ORGANIZER -> BackupOrganizerScreen(toolId, onBack, modifier)
        AdvancedToolId.BACKUP_INTEGRITY_CHECKER -> BackupIntegrityCheckerScreen(toolId, onBack, modifier)
        AdvancedToolId.BACKUP_METADATA_EDITOR -> BackupMetadataEditorScreen(toolId, onBack, modifier)
        AdvancedToolId.BINARY_FILE_INSPECTOR -> BinaryFileInspectorScreen(toolId, onBack, modifier)
        AdvancedToolId.DUPLICATE_FILE_FINDER -> DuplicateFileFinderScreen(toolId, onBack, modifier)

        // 3. JSON & Developer Utilities (11)
        AdvancedToolId.JSON_VIEWER_PRO -> {
            val pending by MetaToolsFileRouter.pendingPayload.collectAsStateWithLifecycle()
            JsonViewerScreen(
                initialPayload = pending?.takeIf {
                    it.action == FmCrossToolAction.JSON_VIEWER || it.action == FmCrossToolAction.JSON_TREE
                },
                onPayloadConsumed = { reqId -> MetaToolsFileRouter.consume(reqId) },
                onOpenBackupTool = { action, title, _ ->
                    onBack()
                    when (action) {
                        FmCrossToolAction.FLAG_ANALYSIS -> metaToolsViewModel.selectToolTab(ActiveToolTab.FLAG_ANALYSIS)
                        FmCrossToolAction.BACKUP_MERGE -> metaToolsViewModel.selectToolTab(ActiveToolTab.BACKUP_MERGE_TOOL)
                        FmCrossToolAction.MAPPING_COMPARATOR -> metaToolsViewModel.selectToolTab(ActiveToolTab.MAPPING_COMPARATOR_BACKUP_UPDATER)
                        else -> Unit
                    }
                },
                onBack = onBack
            )
        }
        AdvancedToolId.JSON_FORMATTER -> JsonFormatterScreen(toolId, onBack, modifier)
        AdvancedToolId.JSON_PATH_FINDER -> JsonPathFinderScreen(toolId, onBack, modifier)
        AdvancedToolId.JSON_SCHEMA_GENERATOR -> JsonSchemaGeneratorScreen(toolId, onBack, modifier)
        AdvancedToolId.JSON_VALIDATOR_PRO -> JsonValidatorProScreen(toolId, onBack, modifier)
        AdvancedToolId.JSON_TREE_VIEWER -> JsonTreeViewerScreen(toolId, onBack, modifier)
        AdvancedToolId.JSON_COMPARE -> JsonCompareScreen(toolId, onBack, modifier)
        AdvancedToolId.XML_VIEWER -> XmlViewerScreen(toolId, onBack, modifier)
        AdvancedToolId.XML_TO_JSON -> XmlToJsonScreen(toolId, onBack, modifier)
        AdvancedToolId.BASE64_TOOL -> Base64ToolScreen(toolId, onBack, modifier)
        AdvancedToolId.HASH_GENERATOR -> HashGeneratorScreen(toolId, onBack, modifier)

        // 4. Instagram Research Tools (10)
        AdvancedToolId.IG_VERSION_TRACKER -> IgVersionTrackerScreen(toolId, onBack, modifier)
        AdvancedToolId.IG_FEATURE_TRACKER -> IgFeatureTrackerScreen(toolId, onBack, modifier)
        AdvancedToolId.METACONFIG_HISTORY -> MetaConfigHistoryScreen(toolId, metaToolsViewModel, onBack, modifier)
        AdvancedToolId.FEATURE_NOTES_MANAGER -> FeatureNotesManagerScreen(toolId, metaToolsViewModel, onBack, modifier)
        AdvancedToolId.IG_BUILD_COMPARATOR -> IgBuildComparatorScreen(toolId, onBack, modifier)
        AdvancedToolId.FLAG_CATEGORY_ANALYZER -> FlagCategoryAnalyzerScreen(toolId, metaToolsViewModel, onBack, modifier)
        AdvancedToolId.SUBFLAG_CODE_FINDER -> SubFlagCodeFinderScreen(toolId, metaToolsViewModel, onBack, modifier)
        AdvancedToolId.FLAG_NAME_GENERATOR -> FlagNameGeneratorScreen(toolId, onBack, modifier)
        AdvancedToolId.FEATURE_CHANGELOG_MAKER -> FeatureChangelogMakerScreen(toolId, onBack, modifier)
        AdvancedToolId.FLAG_COLLECTION_MANAGER -> FlagCollectionManagerScreen(toolId, metaToolsViewModel, onBack, modifier)

        // 5. Productivity Tools (10)
        AdvancedToolId.CLIPBOARD_MANAGER -> ClipboardManagerScreen(toolId, onBack, modifier)
        AdvancedToolId.TEXT_DIFF -> TextDiffScreen(toolId, onBack, modifier)
        AdvancedToolId.MARKDOWN_EDITOR -> MarkdownEditorScreen(toolId, onBack, modifier)
        AdvancedToolId.NOTES_MANAGER -> NotesManagerScreen(toolId, onBack, modifier)
        AdvancedToolId.SNIPPET_MANAGER -> SnippetManagerScreen(toolId, onBack, modifier)
        AdvancedToolId.REGEX_TESTER -> RegexTesterScreen(toolId, onBack, modifier)
        AdvancedToolId.TIMESTAMP_CONVERTER -> TimestampConverterScreen(toolId, onBack, modifier)
        AdvancedToolId.COLOR_CODE_CONVERTER -> ColorCodeConverterScreen(toolId, onBack, modifier)
        AdvancedToolId.UNIT_CONVERTER -> UnitConverterScreen(toolId, onBack, modifier)
        AdvancedToolId.QR_CODE_GENERATOR -> AdvancedQrGeneratorScreen(onBack = onBack, onOpenScanner = onOpenQrScanner, modifier = modifier)

        // 6. Advanced Android Tools (10)
        AdvancedToolId.APK_INFO_VIEWER -> ApkInfoViewerScreen(toolId, onBack, modifier)
        AdvancedToolId.APP_PERMISSION_VIEWER -> AppPermissionViewerScreen(toolId, onBack, modifier)
        AdvancedToolId.DEVICE_INFORMATION -> DeviceInformationScreen(toolId, onBack, modifier)
        AdvancedToolId.SCREEN_INFORMATION -> ScreenInformationScreen(toolId, onBack, modifier)
        AdvancedToolId.FONT_INSPECTOR -> FontInspectorScreen(toolId, onBack, modifier)
        AdvancedToolId.RESOURCE_EXPLORER -> ResourceExplorerScreen(toolId, onBack, modifier)
        AdvancedToolId.LAYOUT_PREVIEWER -> LayoutPreviewerScreen(toolId, onBack, modifier)
        AdvancedToolId.THEME_TESTER -> ThemeTesterScreen(toolId, onBack, modifier)
        AdvancedToolId.ANIMATION_TESTER -> AnimationTesterScreen(toolId, onBack, modifier)
        AdvancedToolId.STORAGE_ANALYZER -> StorageAnalyzerScreen(toolId, onBack, modifier)

        // 7. Direct & MetaTools Utilities (10)
        AdvancedToolId.DIRECT_PROFILE_MANAGER -> DirectProfileManagerScreen(toolId, onBack, modifier)
        AdvancedToolId.CHAT_EXPORTER -> ChatExporterScreen(toolId, onBack, modifier)
        AdvancedToolId.CHAT_BACKUP_MANAGER -> ChatBackupManagerScreen(toolId, onBack, modifier)
        AdvancedToolId.MEDIA_ORGANIZER -> MediaOrganizerScreen(toolId, onBack, modifier)
        AdvancedToolId.NOTIFICATION_TESTER -> NotificationTesterScreen(toolId, onBack, modifier)
        AdvancedToolId.PROFILE_QR_GENERATOR -> ProfileQrGeneratorScreen(toolId, onBack, modifier)
        AdvancedToolId.APP_ACTIVITY_HISTORY -> AppActivityHistoryScreen(toolId, onBack, modifier)
        AdvancedToolId.THEME_PRESET_MANAGER -> ThemePresetManagerScreen(toolId, onBack, modifier)
        AdvancedToolId.CUSTOM_DASHBOARD_BUILDER -> CustomDashboardBuilderScreen(toolId, metaToolsViewModel, onBack, modifier)
        AdvancedToolId.APP_CONFIGURATION_INSPECTOR -> AppConfigurationInspectorScreen(toolId, metaToolsViewModel, onBack, modifier)
    }
}
