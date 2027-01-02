package com.example.data.ui

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.data.theme.AppUiPresetController
import com.example.data.theme.ThemePresetCatalog
import com.example.model.AppUiPreset
import com.example.model.BackgroundConfig
import com.example.model.GradientType
import com.example.model.MetaThemeConfig
import com.example.model.MetaThemeVariant
import com.example.model.ThemeAppearanceMode
import com.example.model.ThemePresetId
import com.example.model.ToolListLayoutMode
import com.example.model.UiAnimationIntensity
import com.example.model.UiCardDensity
import com.example.model.UiCornerPreset
import com.example.model.UiGovernanceState
import com.example.viewmodel.ThemeEngineController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Single source of truth for MetaTools UI governance preferences:
 * - Selected primary theme variant (Default Dark, Light, AMOLED)
 * - Card density, corner radius preset, animation intensity, icon & text scales
 * - Tool enable/disable states (non-destructive)
 * - Settings & group visibility states (core settings protected)
 * - Category visibility & icon presentation (non-destructive)
 * - Independent recovery actions preserving all user files, flags, backups & mappings
 */
object UiPreferencesRepository {

    private const val FILE_NAME = "metatools_ui_governance.json"
    private const val SCHEMA_VERSION = 1

    /** Core settings that cannot be hidden via Settings Management. */
    val PROTECTED_SETTING_IDS: Set<String> = setOf(
        "theme_variants",
        "themes_appearance",
        "settings_management",
        "storage_permissions",
        "about_metatools"
    )

    val PROTECTED_SETTING_GROUP_IDS: Set<String> = setOf(
        "appearance",
        "privacy_security",
        "about"
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var appContext: Context? = null

    private val _state = MutableStateFlow(UiGovernanceState())
    val state: StateFlow<UiGovernanceState> = _state.asStateFlow()

    fun prefsFile(context: Context): File = File(context.filesDir, FILE_NAME)

    fun ensureInitialized(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        val loaded = loadFromDisk(ctx)
        _state.value = loaded
    }

    /** Builds a clean MetaThemeConfig matching one of the 3 primary theme variants. */
    fun buildThemeConfigForVariant(
        variant: MetaThemeVariant,
        current: MetaThemeConfig = ThemePresetCatalog.defaultBlackAndWhiteTheme(),
        cornerRadiusDp: Int = _state.value.cornerPreset.radiusDp,
        density: UiCardDensity = _state.value.cardDensity,
        animIntensity: UiAnimationIntensity = _state.value.animationIntensity,
        textScale: Float = _state.value.textSizeScale
    ): MetaThemeConfig {
        val presetId = when (variant) {
            MetaThemeVariant.DEFAULT_DARK -> ThemePresetId.DEFAULT_BLACK_WHITE
            MetaThemeVariant.LIGHT -> ThemePresetId.MINIMAL_WHITE
            MetaThemeVariant.AMOLED -> ThemePresetId.PURE_AMOLED_BLACK
        }
        val colors = current.colors.copy(
            primaryColor = variant.primaryTextHex,
            secondaryColor = variant.secondaryTextHex,
            accentColor = variant.accentHex,
            backgroundColor = variant.bgHex,
            surfaceColor = variant.surfaceHex,
            cardColor = variant.cardHex,
            dialogColor = variant.cardHex,
            navigationColor = if (variant == MetaThemeVariant.LIGHT) variant.surfaceHex else variant.bgHex,
            toolbarColor = if (variant == MetaThemeVariant.LIGHT) variant.surfaceHex else variant.bgHex,
            selectedItemColor = if (variant == MetaThemeVariant.LIGHT) variant.accentHex else 0xFFFFFFFFL,
            unselectedItemColor = variant.tertiaryTextHex,
            primaryTextColor = variant.primaryTextHex,
            secondaryTextColor = variant.secondaryTextHex,
            disabledTextColor = variant.tertiaryTextHex,
            borderColor = variant.borderHex,
            dividerColor = variant.dividerHex,
            iconColor = variant.primaryTextHex,
            buttonColor = variant.accentHex,
            switchColor = variant.accentHex,
            checkboxColor = variant.accentHex,
            sliderColor = variant.accentHex,
            progressColor = variant.accentHex,
            searchHighlightColor = variant.accentHex,
            errorColor = if (variant.isLight) 0xFFDC2626L else 0xFFEF4444L,
            successColor = variant.accentHex
        )
        return current.copy(
            presetId = presetId,
            themeName = variant.displayName,
            isLightTheme = variant.isLight,
            colors = colors,
            background = BackgroundConfig(
                gradientType = GradientType.NONE,
                gradientColor1 = variant.bgHex,
                gradientColor2 = variant.surfaceHex,
                gradientColor3 = variant.cardHex,
                presetTag = variant.displayName
            ),
            cards = current.cards.copy(
                backgroundColorOverride = variant.cardHex,
                borderColorOverride = variant.borderHex,
                cornerRadiusDp = cornerRadiusDp,
                compactDensity = density == UiCardDensity.COMPACT,
                elevationDp = if (variant.isLight) 1f else 0f,
                borderWidthDp = if (variant.isLight) 0.7f else 0.6f
            ),
            dialogs = current.dialogs.copy(
                backgroundColorOverride = variant.cardHex,
                borderColorOverride = variant.borderHex,
                cornerRadiusDp = (cornerRadiusDp + 4).coerceAtMost(24)
            ),
            bottomNav = current.bottomNav.copy(
                backgroundColorOverride = if (variant == MetaThemeVariant.LIGHT) variant.surfaceHex else variant.bgHex,
                borderColorOverride = variant.dividerHex
            ),
            appBar = current.appBar.copy(
                backgroundColorOverride = if (variant == MetaThemeVariant.LIGHT) variant.surfaceHex else variant.bgHex,
                borderColorOverride = variant.dividerHex,
                textColorOverride = variant.primaryTextHex,
                iconColorOverride = variant.primaryTextHex
            ),
            fonts = current.fonts.copy(
                globalFontScale = textScale.coerceIn(0.85f, 1.3f)
            ),
            animations = current.animations.copy(
                animationsEnabled = animIntensity != UiAnimationIntensity.OFF,
                reducedMotion = animIntensity == UiAnimationIntensity.REDUCED
            ),
            accessibility = current.accessibility.copy(
                disableDecorativeShadows = !variant.isLight
            )
        )
    }

    fun selectThemeVariant(variant: MetaThemeVariant, context: Context? = null, syncEngine: Boolean = true) {
        update(context) { it.copy(themeVariant = variant) }
        if (syncEngine) {
            val targetCtx = context?.applicationContext ?: appContext
            AppUiPresetController.selectPreset(AppUiPreset.DEFAULT, targetCtx)
            AppUiPresetController.selectAppearanceMode(
                if (variant.isLight) ThemeAppearanceMode.LIGHT else ThemeAppearanceMode.DARK,
                targetCtx
            )
            val currentCfg = ThemeEngineController.appliedConfig.value
            val updatedCfg = buildThemeConfigForVariant(variant, currentCfg)
            ThemeEngineController.applyConfigDirectly(updatedCfg, "Theme: ${variant.displayName}")
        }
    }

    fun update(context: Context? = null, transform: (UiGovernanceState) -> UiGovernanceState) {
        val next = transform(_state.value)
        _state.value = next
        val ctx = context?.applicationContext ?: appContext
        if (ctx != null) {
            appContext = ctx
            scope.launch { saveToDisk(ctx, next) }
        }
    }

    fun updateSync(context: Context, transform: (UiGovernanceState) -> UiGovernanceState) {
        appContext = context.applicationContext
        val next = transform(_state.value)
        _state.value = next
        saveToDisk(context.applicationContext, next)
    }

    // --- Tool visibility ---

    fun setToolEnabled(toolKey: String, enabled: Boolean, context: Context? = null) {
        update(context) { s ->
            val updated = if (enabled) s.disabledToolKeys - toolKey else s.disabledToolKeys + toolKey
            s.copy(disabledToolKeys = updated)
        }
    }

    fun setAllToolsEnabled(allKeys: Collection<String>, enabled: Boolean, context: Context? = null) {
        update(context) { s ->
            s.copy(disabledToolKeys = if (enabled) emptySet() else allKeys.toSet())
        }
    }

    fun isToolEnabled(toolKey: String): Boolean = toolKey !in _state.value.disabledToolKeys

    // --- Settings visibility (protects essential items) ---

    fun setSettingVisible(settingId: String, visible: Boolean, context: Context? = null) {
        if (!visible && settingId in PROTECTED_SETTING_IDS) return
        update(context) { s ->
            val updated = if (visible) s.hiddenSettingIds - settingId else s.hiddenSettingIds + settingId
            s.copy(hiddenSettingIds = updated)
        }
    }

    fun setSettingGroupVisible(groupId: String, visible: Boolean, context: Context? = null) {
        if (!visible && groupId in PROTECTED_SETTING_GROUP_IDS) return
        update(context) { s ->
            val updated = if (visible) s.hiddenSettingGroupIds - groupId else s.hiddenSettingGroupIds + groupId
            s.copy(hiddenSettingGroupIds = updated)
        }
    }

    fun hideOptionalSettings(optionalSettingIds: Collection<String>, optionalGroupIds: Collection<String>, context: Context? = null) {
        update(context) { s ->
            s.copy(
                hiddenSettingIds = optionalSettingIds.filterNot { it in PROTECTED_SETTING_IDS }.toSet(),
                hiddenSettingGroupIds = optionalGroupIds.filterNot { it in PROTECTED_SETTING_GROUP_IDS }.toSet()
            )
        }
    }

    // --- Category visibility ---

    fun setFlagCategoryVisible(categoryId: String, visible: Boolean, context: Context? = null) {
        update(context) { s ->
            s.copy(hiddenFlagCategoryIds = if (visible) s.hiddenFlagCategoryIds - categoryId else s.hiddenFlagCategoryIds + categoryId)
        }
    }

    fun setToolCategoryVisible(categoryKey: String, visible: Boolean, context: Context? = null) {
        update(context) { s ->
            s.copy(hiddenToolCategoryKeys = if (visible) s.hiddenToolCategoryKeys - categoryKey else s.hiddenToolCategoryKeys + categoryKey)
        }
    }

    fun setPdfCategoryVisible(categoryKey: String, visible: Boolean, context: Context? = null) {
        update(context) { s ->
            s.copy(hiddenPdfCategoryKeys = if (visible) s.hiddenPdfCategoryKeys - categoryKey else s.hiddenPdfCategoryKeys + categoryKey)
        }
    }

    fun hideOptionalCategories(
        flagIds: Collection<String>,
        toolKeys: Collection<String>,
        pdfKeys: Collection<String>,
        context: Context? = null
    ) {
        update(context) { s ->
            s.copy(
                hiddenFlagCategoryIds = flagIds.toSet(),
                hiddenToolCategoryKeys = toolKeys.toSet(),
                hiddenPdfCategoryKeys = pdfKeys.toSet()
            )
        }
    }

    // --- Separate Independent Recovery Actions (never delete user data!) ---

    fun restoreDefaultAppearance(context: Context? = null, syncEngine: Boolean = true) {
        update(context) { s ->
            s.copy(
                themeVariant = MetaThemeVariant.DEFAULT_DARK,
                cardDensity = UiCardDensity.STANDARD,
                cornerPreset = UiCornerPreset.TELEGRAM,
                animationIntensity = UiAnimationIntensity.STANDARD,
                iconSizeScale = 1.0f,
                textSizeScale = 1.0f,
                toolListLayout = ToolListLayoutMode.GROUPED_LIST,
                showCategoryIcons = true,
                homeShowStats = true,
                homeShowQuickActions = true,
                homeShowRecentTools = true,
                homeShowRecentBackups = true,
                homeShowRecentActivity = true
            )
        }
        if (syncEngine) {
            selectThemeVariant(MetaThemeVariant.DEFAULT_DARK, context, syncEngine = true)
        }
    }

    fun restoreDefaultToolVisibility(context: Context? = null) {
        update(context) { it.copy(disabledToolKeys = emptySet()) }
    }

    fun restoreDefaultSettingsVisibility(context: Context? = null) {
        update(context) { it.copy(hiddenSettingIds = emptySet(), hiddenSettingGroupIds = emptySet()) }
    }

    fun restoreDefaultCategoryVisibility(context: Context? = null) {
        update(context) {
            it.copy(
                hiddenFlagCategoryIds = emptySet(),
                hiddenToolCategoryKeys = emptySet(),
                hiddenPdfCategoryKeys = emptySet(),
                showCategoryIcons = true,
                categorySortAlphabetical = false
            )
        }
    }

    fun resetForTest() {
        _state.value = UiGovernanceState()
    }

    // --- Atomic JSON Persistence ---

    private fun loadFromDisk(context: Context): UiGovernanceState {
        val file = prefsFile(context)
        if (!file.exists()) return UiGovernanceState()
        return runCatching {
            val j = JSONObject(file.readText(Charsets.UTF_8))
            UiGovernanceState(
                schemaVersion = j.optInt("schemaVersion", SCHEMA_VERSION),
                themeVariant = MetaThemeVariant.fromId(j.optString("themeVariant", MetaThemeVariant.DEFAULT_DARK.id)),
                cardDensity = UiCardDensity.fromId(j.optString("cardDensity", UiCardDensity.STANDARD.id)),
                cornerPreset = UiCornerPreset.fromId(j.optString("cornerPreset", UiCornerPreset.TELEGRAM.id)),
                animationIntensity = UiAnimationIntensity.fromId(j.optString("animationIntensity", UiAnimationIntensity.STANDARD.id)),
                iconSizeScale = j.optDouble("iconSizeScale", 1.0).toFloat().coerceIn(0.85f, 1.25f),
                textSizeScale = j.optDouble("textSizeScale", 1.0).toFloat().coerceIn(0.85f, 1.25f),
                toolListLayout = ToolListLayoutMode.fromId(j.optString("toolListLayout", ToolListLayoutMode.GROUPED_LIST.id)),
                showCategoryIcons = j.optBoolean("showCategoryIcons", true),
                categorySortAlphabetical = j.optBoolean("categorySortAlphabetical", false),
                showCompactPopupScrollHint = j.optBoolean("showCompactPopupScrollHint", true),
                homeShowStats = j.optBoolean("homeShowStats", true),
                homeShowQuickActions = j.optBoolean("homeShowQuickActions", true),
                homeShowRecentTools = j.optBoolean("homeShowRecentTools", true),
                homeShowRecentBackups = j.optBoolean("homeShowRecentBackups", true),
                homeShowRecentActivity = j.optBoolean("homeShowRecentActivity", true),
                notificationsBackupAlerts = j.optBoolean("notificationsBackupAlerts", true),
                notificationsUpdateAlerts = j.optBoolean("notificationsUpdateAlerts", true),
                privacyHidePreviewsInRecents = j.optBoolean("privacyHidePreviewsInRecents", false),
                hapticFeedbackEnabled = j.optBoolean("hapticFeedbackEnabled", true),
                disabledToolKeys = j.optStringSet("disabledToolKeys"),
                hiddenSettingIds = j.optStringSet("hiddenSettingIds") - PROTECTED_SETTING_IDS,
                hiddenSettingGroupIds = j.optStringSet("hiddenSettingGroupIds") - PROTECTED_SETTING_GROUP_IDS,
                hiddenFlagCategoryIds = j.optStringSet("hiddenFlagCategoryIds"),
                hiddenToolCategoryKeys = j.optStringSet("hiddenToolCategoryKeys"),
                hiddenPdfCategoryKeys = j.optStringSet("hiddenPdfCategoryKeys")
            )
        }.getOrDefault(UiGovernanceState())
    }

    private fun saveToDisk(context: Context, s: UiGovernanceState) {
        val file = prefsFile(context)
        val tmp = File(context.filesDir, "$FILE_NAME.tmp")
        val j = JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("themeVariant", s.themeVariant.id)
            put("cardDensity", s.cardDensity.id)
            put("cornerPreset", s.cornerPreset.id)
            put("animationIntensity", s.animationIntensity.id)
            put("iconSizeScale", s.iconSizeScale.toDouble())
            put("textSizeScale", s.textSizeScale.toDouble())
            put("toolListLayout", s.toolListLayout.id)
            put("showCategoryIcons", s.showCategoryIcons)
            put("categorySortAlphabetical", s.categorySortAlphabetical)
            put("showCompactPopupScrollHint", s.showCompactPopupScrollHint)
            put("homeShowStats", s.homeShowStats)
            put("homeShowQuickActions", s.homeShowQuickActions)
            put("homeShowRecentTools", s.homeShowRecentTools)
            put("homeShowRecentBackups", s.homeShowRecentBackups)
            put("homeShowRecentActivity", s.homeShowRecentActivity)
            put("notificationsBackupAlerts", s.notificationsBackupAlerts)
            put("notificationsUpdateAlerts", s.notificationsUpdateAlerts)
            put("privacyHidePreviewsInRecents", s.privacyHidePreviewsInRecents)
            put("hapticFeedbackEnabled", s.hapticFeedbackEnabled)
            put("disabledToolKeys", JSONArray(s.disabledToolKeys.sorted()))
            put("hiddenSettingIds", JSONArray((s.hiddenSettingIds - PROTECTED_SETTING_IDS).sorted()))
            put("hiddenSettingGroupIds", JSONArray((s.hiddenSettingGroupIds - PROTECTED_SETTING_GROUP_IDS).sorted()))
            put("hiddenFlagCategoryIds", JSONArray(s.hiddenFlagCategoryIds.sorted()))
            put("hiddenToolCategoryKeys", JSONArray(s.hiddenToolCategoryKeys.sorted()))
            put("hiddenPdfCategoryKeys", JSONArray(s.hiddenPdfCategoryKeys.sorted()))
            put("updatedAtMs", System.currentTimeMillis())
        }
        runCatching {
            tmp.writeText(j.toString(2), Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        }
    }

    private fun JSONObject.optStringSet(key: String): Set<String> {
        val arr = optJSONArray(key) ?: return emptySet()
        return buildSet {
            for (i in 0 until arr.length()) {
                arr.optString(i)?.takeIf { it.isNotBlank() }?.let(::add)
            }
        }
    }
}

val LocalUiGovernance = staticCompositionLocalOf { UiGovernanceState() }
