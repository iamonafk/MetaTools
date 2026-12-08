package com.example.data.theme

import android.content.Context
import com.example.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Calendar

/**
 * Atomic JSON storage, validation, import/export, saved theme gallery, history timeline,
 * and scheduled Day/Night switching for MetaThemeConfig.
 */
object ThemeStorageRepository {

    private const val THEMES_DIR = "themes_store"
    private const val ACTIVE_FILE = "active_theme.json"
    private const val SAVED_FILE = "saved_themes.json"
    private const val HISTORY_FILE = "theme_history.json"
    private const val RECENT_IDS_FILE = "recent_theme_ids.json"

    private fun storeDir(context: Context): File =
        File(context.filesDir, THEMES_DIR).apply { if (!exists()) mkdirs() }

    suspend fun loadActiveTheme(context: Context): MetaThemeConfig = withContext(Dispatchers.IO) {
        val file = File(storeDir(context), ACTIVE_FILE)
        if (!file.exists()) return@withContext ThemePresetCatalog.defaultBlackAndWhiteTheme()
        runCatching {
            val json = JSONObject(file.readText())
            deserializeThemeConfig(json)
        }.getOrElse {
            ThemePresetCatalog.defaultBlackAndWhiteTheme()
        }
    }

    suspend fun saveActiveTheme(context: Context, config: MetaThemeConfig) = withContext(Dispatchers.IO) {
        val file = File(storeDir(context), ACTIVE_FILE)
        val temp = File(storeDir(context), "$ACTIVE_FILE.tmp")
        runCatching {
            temp.writeText(serializeThemeConfig(config).toString(2))
            if (!temp.renameTo(file)) {
                temp.copyTo(file, overwrite = true)
                temp.delete()
            }
        }
    }

    suspend fun loadSavedThemes(context: Context): List<SavedCustomTheme> = withContext(Dispatchers.IO) {
        val file = File(storeDir(context), SAVED_FILE)
        if (!file.exists()) return@withContext emptyList()
        runCatching {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).mapNotNull { idx ->
                runCatching {
                    val obj = arr.getJSONObject(idx)
                    SavedCustomTheme(
                        id = obj.getString("id"),
                        name = obj.getString("name"),
                        createdAtMs = obj.optLong("createdAtMs", 0L),
                        updatedAtMs = obj.optLong("updatedAtMs", 0L),
                        isFavorite = obj.optBoolean("isFavorite", false),
                        config = deserializeThemeConfig(obj.getJSONObject("config"))
                    )
                }.getOrNull()
            }
        }.getOrDefault(emptyList())
    }

    suspend fun saveSavedThemes(context: Context, list: List<SavedCustomTheme>) = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("name", item.name)
                put("createdAtMs", item.createdAtMs)
                put("updatedAtMs", item.updatedAtMs)
                put("isFavorite", item.isFavorite)
                put("config", serializeThemeConfig(item.config))
            })
        }
        val file = File(storeDir(context), SAVED_FILE)
        file.writeText(arr.toString(2))
    }

    suspend fun loadHistory(context: Context): List<ThemeHistoryEntry> = withContext(Dispatchers.IO) {
        val file = File(storeDir(context), HISTORY_FILE)
        if (!file.exists()) return@withContext emptyList()
        runCatching {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).mapNotNull { idx ->
                runCatching {
                    val obj = arr.getJSONObject(idx)
                    ThemeHistoryEntry(
                        id = obj.getString("id"),
                        label = obj.getString("label"),
                        timestampMs = obj.optLong("timestampMs", 0L),
                        config = deserializeThemeConfig(obj.getJSONObject("config"))
                    )
                }.getOrNull()
            }
        }.getOrDefault(emptyList())
    }

    suspend fun saveHistory(context: Context, entries: List<ThemeHistoryEntry>) = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        entries.forEach { entry ->
            arr.put(JSONObject().apply {
                put("id", entry.id)
                put("label", entry.label)
                put("timestampMs", entry.timestampMs)
                put("config", serializeThemeConfig(entry.config))
            })
        }
        File(storeDir(context), HISTORY_FILE).writeText(arr.toString(2))
    }

    suspend fun loadRecentThemeIds(context: Context): List<String> = withContext(Dispatchers.IO) {
        val file = File(storeDir(context), RECENT_IDS_FILE)
        if (!file.exists()) return@withContext emptyList()
        runCatching {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map { arr.getString(it) }
        }.getOrDefault(emptyList())
    }

    suspend fun saveRecentThemeIds(context: Context, ids: List<String>) = withContext(Dispatchers.IO) {
        val arr = JSONArray().apply { ids.forEach { put(it) } }
        File(storeDir(context), RECENT_IDS_FILE).writeText(arr.toString())
    }

    /**
     * Exports a single MetaThemeConfig into validated portable JSON with schema metadata.
     */
    fun exportThemeJson(config: MetaThemeConfig): String {
        val root = JSONObject().apply {
            put("metatoolsThemeSchema", "2.11.97")
            put("exportedAtMs", System.currentTimeMillis())
            put("theme", serializeThemeConfig(config))
        }
        return root.toString(2)
    }

    /**
     * Exports active theme + saved themes library into one full backup JSON payload.
     */
    fun exportFullBackupJson(active: MetaThemeConfig, saved: List<SavedCustomTheme>): String {
        val savedArr = JSONArray()
        saved.forEach { item ->
            savedArr.put(JSONObject().apply {
                put("id", item.id)
                put("name", item.name)
                put("createdAtMs", item.createdAtMs)
                put("updatedAtMs", item.updatedAtMs)
                put("isFavorite", item.isFavorite)
                put("config", serializeThemeConfig(item.config))
            })
        }
        return JSONObject().apply {
            put("metatoolsThemeBackup", "2.11.97")
            put("exportedAtMs", System.currentTimeMillis())
            put("activeTheme", serializeThemeConfig(active))
            put("savedThemes", savedArr)
        }.toString(2)
    }

    /**
     * Imports either a single exported theme JSON or a full raw MetaThemeConfig JSON object.
     */
    fun importThemeJson(rawJson: String, strictValidation: Boolean = true): Result<MetaThemeConfig> = runCatching {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty() || !trimmed.startsWith("{")) {
            throw IllegalArgumentException("Invalid JSON object")
        }
        val root = JSONObject(trimmed)
        val themeObj = when {
            root.has("theme") -> root.getJSONObject("theme")
            root.has("activeTheme") -> root.getJSONObject("activeTheme")
            else -> root
        }
        if (strictValidation && !themeObj.has("colors")) {
            throw IllegalArgumentException("Missing required 'colors' section in theme JSON")
        }
        deserializeThemeConfig(themeObj)
    }

    /**
     * Checks scheduled auto Day/Night or System Dark Mode switch and returns the desired preset ID
     * if automatic switching should be applied.
     */
    fun evaluateAutomaticPreset(
        config: MetaThemeConfig,
        isSystemDark: Boolean,
        currentHour24: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    ): ThemePresetId? {
        if (config.schedule.scheduledAutoSwitchEnabled) {
            val dayStart = config.schedule.dayStartHour.coerceIn(0, 23)
            val nightStart = config.schedule.nightStartHour.coerceIn(0, 23)
            val isDayTime = if (dayStart < nightStart) {
                currentHour24 in dayStart until nightStart
            } else {
                currentHour24 >= dayStart || currentHour24 < nightStart
            }
            val targetId = if (isDayTime) config.schedule.dayThemeId else config.schedule.nightThemeId
            val targetPreset = ThemePresetId.entries.firstOrNull { it.id == targetId }
            if (targetPreset != null && targetPreset != config.presetId) {
                return targetPreset
            }
        } else if (config.systemBars.followSystemDarkMode) {
            val targetId = if (isSystemDark) config.systemBars.autoDarkThemeId else config.systemBars.autoLightThemeId
            val targetPreset = ThemePresetId.entries.firstOrNull { it.id == targetId }
            if (targetPreset != null && targetPreset != config.presetId) {
                return targetPreset
            }
        }
        return null
    }

    // region Serialization

    fun serializeThemeConfig(config: MetaThemeConfig): JSONObject = JSONObject().apply {
        put("presetId", config.presetId.id)
        put("themeName", config.themeName)
        put("isLightTheme", config.isLightTheme)
        put("background", serializeBackground(config.background, config.advanced.exportIncludePhotoTransforms))
        put("colors", serializeColors(config.colors))
        put("fonts", serializeFonts(config.fonts, config.advanced.exportIncludeFontMetadata))
        put("appBar", serializeAppBar(config.appBar))
        put("bottomNav", serializeBottomNav(config.bottomNav))
        put("cards", serializeCards(config.cards))
        put("buttons", serializeButtons(config.buttons))
        put("icons", serializeIcons(config.icons))
        put("dialogs", serializeDialogs(config.dialogs))
        put("searchUi", serializeSearchUi(config.searchUi))
        put("controls", serializeControls(config.controls))
        put("animations", serializeAnimations(config.animations))
        put("layout", serializeLayout(config.layout))
        put("systemBars", serializeSystemBars(config.systemBars))
        put("accessibility", serializeAccessibility(config.accessibility))
        put("settingsUi", serializeSettingsUi(config.settingsUi))
        put("advanced", serializeAdvanced(config.advanced))
        put("performance", serializePerformance(config.performance))
        if (config.advanced.exportIncludeScreenOverrides) {
            put("screenOverrides", serializeScreenOverrides(config.screenOverrides))
        }
        put("schedule", serializeSchedule(config.schedule))
    }

    private fun serializePhoto(p: PhotoTransformConfig) = JSONObject().apply {
        if (p.internalFilePath != null) put("internalFilePath", p.internalFilePath)
        if (p.sourceDisplayName != null) put("sourceDisplayName", p.sourceDisplayName)
        put("widthPx", p.widthPx)
        put("heightPx", p.heightPx)
        put("scaleType", p.scaleType.name)
        put("opacity", p.opacity.toDouble())
        put("brightness", p.brightness.toDouble())
        put("contrast", p.contrast.toDouble())
        put("blurEnabled", p.blurEnabled)
        put("blurIntensity", p.blurIntensity.toDouble())
        put("darkOverlayEnabled", p.darkOverlayEnabled)
        put("darkOverlayOpacity", p.darkOverlayOpacity.toDouble())
        put("autoReadabilityGuard", p.autoReadabilityGuard)
        put("zoom", p.zoom.toDouble())
        put("offsetX", p.offsetX.toDouble())
        put("offsetY", p.offsetY.toDouble())
        put("rotationDegrees", p.rotationDegrees)
        put("cropLeft", p.cropLeft.toDouble())
        put("cropTop", p.cropTop.toDouble())
        put("cropRight", p.cropRight.toDouble())
        put("cropBottom", p.cropBottom.toDouble())
    }

    private fun deserializePhoto(obj: JSONObject?): PhotoTransformConfig {
        if (obj == null) return PhotoTransformConfig()
        return PhotoTransformConfig(
            internalFilePath = obj.optString("internalFilePath").takeIf { it.isNotBlank() },
            sourceDisplayName = obj.optString("sourceDisplayName").takeIf { it.isNotBlank() },
            widthPx = obj.optInt("widthPx", 0),
            heightPx = obj.optInt("heightPx", 0),
            scaleType = enumOrDefault(obj.optString("scaleType"), PhotoScaleType.CENTER_CROP),
            opacity = obj.optDouble("opacity", 0.85).toFloat().coerceIn(0f, 1f),
            brightness = obj.optDouble("brightness", 0.0).toFloat().coerceIn(-0.5f, 0.5f),
            contrast = obj.optDouble("contrast", 1.0).toFloat().coerceIn(0.5f, 2.0f),
            blurEnabled = obj.optBoolean("blurEnabled", false),
            blurIntensity = obj.optDouble("blurIntensity", 8.0).toFloat().coerceIn(0f, 25f),
            darkOverlayEnabled = obj.optBoolean("darkOverlayEnabled", true),
            darkOverlayOpacity = obj.optDouble("darkOverlayOpacity", 0.55).toFloat().coerceIn(0f, 0.95f),
            autoReadabilityGuard = obj.optBoolean("autoReadabilityGuard", true),
            zoom = obj.optDouble("zoom", 1.0).toFloat().coerceIn(0.5f, 3.0f),
            offsetX = obj.optDouble("offsetX", 0.0).toFloat().coerceIn(-1f, 1f),
            offsetY = obj.optDouble("offsetY", 0.0).toFloat().coerceIn(-1f, 1f),
            rotationDegrees = obj.optInt("rotationDegrees", 0),
            cropLeft = obj.optDouble("cropLeft", 0.0).toFloat().coerceIn(0f, 0.9f),
            cropTop = obj.optDouble("cropTop", 0.0).toFloat().coerceIn(0f, 0.9f),
            cropRight = obj.optDouble("cropRight", 1.0).toFloat().coerceIn(0.1f, 1f),
            cropBottom = obj.optDouble("cropBottom", 1.0).toFloat().coerceIn(0.1f, 1f)
        )
    }

    private fun serializeBackground(b: BackgroundConfig, includePhoto: Boolean) = JSONObject().apply {
        if (includePhoto) {
            put("globalPhoto", serializePhoto(b.globalPhoto))
            put("screenPhotos", JSONObject().apply {
                b.screenPhotos.forEach { (k, v) -> put(k.name, serializePhoto(v)) }
            })
        }
        put("perScreenColors", JSONObject().apply {
            b.perScreenColors.forEach { (k, v) -> put(k.name, v) }
        })
        put("gradientType", b.gradientType.name)
        put("gradientColor1", b.gradientColor1)
        put("gradientColor2", b.gradientColor2)
        put("gradientColor3", b.gradientColor3)
        put("gradientDirection", b.gradientDirection.name)
        put("gradientIntensity", b.gradientIntensity.toDouble())
        put("presetTag", b.presetTag)
    }

    private fun serializeColors(c: ThemeColorConfig) = JSONObject().apply {
        put("primaryColor", c.primaryColor); put("secondaryColor", c.secondaryColor)
        put("accentColor", c.accentColor); put("backgroundColor", c.backgroundColor)
        put("surfaceColor", c.surfaceColor); put("cardColor", c.cardColor)
        put("dialogColor", c.dialogColor); put("navigationColor", c.navigationColor)
        put("toolbarColor", c.toolbarColor); put("selectedItemColor", c.selectedItemColor)
        put("unselectedItemColor", c.unselectedItemColor); put("primaryTextColor", c.primaryTextColor)
        put("secondaryTextColor", c.secondaryTextColor); put("disabledTextColor", c.disabledTextColor)
        put("borderColor", c.borderColor); put("dividerColor", c.dividerColor)
        put("iconColor", c.iconColor); put("buttonColor", c.buttonColor)
        put("switchColor", c.switchColor); put("checkboxColor", c.checkboxColor)
        put("sliderColor", c.sliderColor); put("progressColor", c.progressColor)
        put("searchHighlightColor", c.searchHighlightColor); put("errorColor", c.errorColor)
        put("successColor", c.successColor)
    }

    private fun serializeFonts(f: FontThemeConfig, includeImported: Boolean) = JSONObject().apply {
        put("activeGlobalFontId", f.activeGlobalFontId)
        put("globalFontScale", f.globalFontScale.toDouble())
        put("headingSizeSp", f.headingSizeSp.toDouble())
        put("bodySizeSp", f.bodySizeSp.toDouble())
        put("globalFontWeight", f.globalFontWeight)
        put("letterSpacingSp", f.letterSpacingSp.toDouble())
        put("lineHeightMultiplier", f.lineHeightMultiplier.toDouble())
        put("textAlignment", f.textAlignment.name)
        put("fallbackMonospaceForCodes", f.fallbackMonospaceForCodes)
        put("applyHeadingToFlagNames", f.applyHeadingToFlagNames)
        put("boldCategoryHeaders", f.boldCategoryHeaders)
        put("slotConfigs", JSONObject().apply {
            f.slotConfigs.forEach { (slot, sc) ->
                put(slot.name, JSONObject().apply {
                    put("fontId", sc.fontId)
                    put("scaleMultiplier", sc.scaleMultiplier.toDouble())
                    put("weight", sc.weight)
                    put("letterSpacingSp", sc.letterSpacingSp.toDouble())
                })
            }
        })
        if (includeImported) {
            put("importedFonts", JSONArray().apply {
                f.importedFonts.forEach { rf ->
                    put(JSONObject().apply {
                        put("id", rf.id); put("displayName", rf.displayName)
                        put("filePath", rf.filePath); put("isSystemFont", rf.isSystemFont)
                        put("familyCategory", rf.familyCategory); put("isValid", rf.isValid)
                        put("addedAtMs", rf.addedAtMs)
                    })
                }
            })
        }
        put("favoriteFontIds", JSONArray().apply { f.favoriteFontIds.forEach { put(it) } })
        put("recentFontIds", JSONArray().apply { f.recentFontIds.forEach { put(it) } })
    }

    private fun serializeAppBar(a: AppBarConfig) = JSONObject().apply {
        put("heightDp", a.heightDp)
        a.backgroundColorOverride?.let { put("backgroundColorOverride", it) }
        a.textColorOverride?.let { put("textColorOverride", it) }
        a.iconColorOverride?.let { put("iconColorOverride", it) }
        put("titleSizeSp", a.titleSizeSp.toDouble())
        put("titleWeight", a.titleWeight)
        put("titleAlign", a.titleAlign.name)
        put("showLogoInTitle", a.showLogoInTitle)
        put("showSearchIcon", a.showSearchIcon)
        put("showSettingsIcon", a.showSettingsIcon)
        put("iconOrder", a.iconOrder.name)
        put("elevationDp", a.elevationDp.toDouble())
        put("showBorder", a.showBorder)
        a.borderColorOverride?.let { put("borderColorOverride", it) }
        put("showDivider", a.showDivider)
        put("transparency", a.transparency.toDouble())
        put("horizontalPaddingDp", a.horizontalPaddingDp)
        put("compactMode", a.compactMode)
        put("largeHeaderMode", a.largeHeaderMode)
        put("stickyToolbar", a.stickyToolbar)
        put("scrollBehavior", a.scrollBehavior.name)
        put("animateTitleChange", a.animateTitleChange)
        put("hideInScrollFocus", a.hideInScrollFocus)
        put("presetStyle", a.presetStyle)
    }

    private fun serializeBottomNav(n: BottomNavConfig) = JSONObject().apply {
        n.backgroundColorOverride?.let { put("backgroundColorOverride", it) }
        put("heightDp", n.heightDp); put("iconSizeDp", n.iconSizeDp)
        put("labelSizeSp", n.labelSizeSp.toDouble())
        n.activeIconColorOverride?.let { put("activeIconColorOverride", it) }
        n.inactiveIconColorOverride?.let { put("inactiveIconColorOverride", it) }
        n.activeLabelColorOverride?.let { put("activeLabelColorOverride", it) }
        n.inactiveLabelColorOverride?.let { put("inactiveLabelColorOverride", it) }
        n.selectedBgColorOverride?.let { put("selectedBgColorOverride", it) }
        put("showTopBorder", n.showTopBorder)
        n.borderColorOverride?.let { put("borderColorOverride", it) }
        put("elevationDp", n.elevationDp.toDouble())
        put("itemHorizontalPaddingDp", n.itemHorizontalPaddingDp)
        put("iconLabelSpacingDp", n.iconLabelSpacingDp)
        put("showLabels", n.showLabels); put("showIcons", n.showIcons)
        put("showActiveIndicator", n.showActiveIndicator)
        put("indicatorShape", n.indicatorShape.name)
        n.indicatorColorOverride?.let { put("indicatorColorOverride", it) }
        put("transparency", n.transparency.toDouble())
        put("animateTabSwitch", n.animateTabSwitch)
        put("compactNavMode", n.compactNavMode); put("largeNavMode", n.largeNavMode)
        put("boldSelectedLabel", n.boldSelectedLabel); put("presetStyle", n.presetStyle)
    }

    private fun serializeCards(c: CardStyleConfig) = JSONObject().apply {
        put("containerStyle", c.containerStyle.name)
        c.backgroundColorOverride?.let { put("backgroundColorOverride", it) }
        put("showBorder", c.showBorder)
        c.borderColorOverride?.let { put("borderColorOverride", it) }
        put("borderWidthDp", c.borderWidthDp.toDouble())
        put("cornerRadiusDp", c.cornerRadiusDp)
        put("innerPaddingDp", c.innerPaddingDp)
        put("horizontalMarginDp", c.horizontalMarginDp)
        put("verticalSpacingDp", c.verticalSpacingDp)
        put("elevationDp", c.elevationDp.toDouble())
        put("shadowIntensity", c.shadowIntensity.toDouble())
        put("transparency", c.transparency.toDouble())
        put("minHeightDp", c.minHeightDp); put("maxWidthDp", c.maxWidthDp)
        put("compactDensity", c.compactDensity); put("expandedDensity", c.expandedDensity)
        put("showInternalDividers", c.showInternalDividers)
        c.selectedBgColorOverride?.let { put("selectedBgColorOverride", it) }
        put("pressedAlpha", c.pressedAlpha.toDouble())
        put("disabledAlpha", c.disabledAlpha.toDouble())
        put("animateStateChange", c.animateStateChange)
        put("showAccentStrip", c.showAccentStrip)
        put("applyToFlagCards", c.applyToFlagCards)
        put("applyToCategoryCards", c.applyToCategoryCards)
        put("presetStyle", c.presetStyle)
    }

    private fun serializeButtons(b: ButtonStyleConfig) = JSONObject().apply {
        put("defaultVariant", b.defaultVariant.name); put("widthMode", b.widthMode.name)
        b.backgroundColorOverride?.let { put("backgroundColorOverride", it) }
        b.textColorOverride?.let { put("textColorOverride", it) }
        b.iconColorOverride?.let { put("iconColorOverride", it) }
        put("heightDp", b.heightDp); put("cornerRadiusDp", b.cornerRadiusDp)
        put("showBorder", b.showBorder)
        b.borderColorOverride?.let { put("borderColorOverride", it) }
        put("borderWidthDp", b.borderWidthDp.toDouble())
        put("horizontalPaddingDp", b.horizontalPaddingDp)
        put("verticalPaddingDp", b.verticalPaddingDp)
        put("textSizeSp", b.textSizeSp.toDouble()); put("fontWeight", b.fontWeight)
        put("elevationDp", b.elevationDp.toDouble()); put("transparency", b.transparency.toDouble())
        put("pressedScale", b.pressedScale.toDouble()); put("disabledAlpha", b.disabledAlpha.toDouble())
        put("showLoadingSpinnerOnBusy", b.showLoadingSpinnerOnBusy)
        put("iconSpacingDp", b.iconSpacingDp); put("uppercaseLabels", b.uppercaseLabels)
        put("animatePress", b.animatePress); put("outlinedUseAccentBorder", b.outlinedUseAccentBorder)
        put("textButtonUnderline", b.textButtonUnderline); put("presetStyle", b.presetStyle)
    }

    private fun serializeIcons(i: IconStyleConfig) = JSONObject().apply {
        put("globalSizeDp", i.globalSizeDp); put("toolbarIconSizeDp", i.toolbarIconSizeDp)
        put("navIconSizeDp", i.navIconSizeDp); put("settingsIconSizeDp", i.settingsIconSizeDp)
        put("flagActionIconSizeDp", i.flagActionIconSizeDp)
        i.primaryColorOverride?.let { put("primaryColorOverride", it) }
        i.activeColorOverride?.let { put("activeColorOverride", it) }
        i.inactiveColorOverride?.let { put("inactiveColorOverride", it) }
        put("showIconBackground", i.showIconBackground)
        i.iconBgColorOverride?.let { put("iconBgColorOverride", it) }
        put("iconBgShape", i.iconBgShape.name); put("iconPaddingDp", i.iconPaddingDp)
        put("strokeAlpha", i.strokeAlpha.toDouble()); put("iconAlpha", i.iconAlpha.toDouble())
        put("visualStyle", i.visualStyle.name); put("highContrastIcons", i.highContrastIcons)
        put("monochromeIcons", i.monochromeIcons); put("centerAlignIcons", i.centerAlignIcons)
        put("labelIconSpacingDp", i.labelIconSpacingDp)
        put("animateIconTint", i.animateIconTint); put("iconSetPreset", i.iconSetPreset)
        put("preserveCustomXmlIcons", i.preserveCustomXmlIcons)
        put("accentTintForPrimaryActions", i.accentTintForPrimaryActions)
        put("crispVectorRendering", i.crispVectorRendering)
    }

    private fun serializeDialogs(d: DialogSheetConfig) = JSONObject().apply {
        d.backgroundColorOverride?.let { put("backgroundColorOverride", it) }
        put("scrimColor", d.scrimColor); put("scrimAlpha", d.scrimAlpha.toDouble())
        put("cornerRadiusDp", d.cornerRadiusDp); put("showBorder", d.showBorder)
        d.borderColorOverride?.let { put("borderColorOverride", it) }
        put("borderWidthDp", d.borderWidthDp.toDouble()); put("paddingDp", d.paddingDp)
        put("titleSizeSp", d.titleSizeSp.toDouble()); put("bodySizeSp", d.bodySizeSp.toDouble())
        put("buttonRowSpacingDp", d.buttonRowSpacingDp); put("elevationDp", d.elevationDp.toDouble())
        put("transparency", d.transparency.toDouble()); put("showDragHandle", d.showDragHandle)
        put("preferredPosition", d.preferredPosition.name)
        put("maxWidthDp", d.maxWidthDp); put("maxHeightFraction", d.maxHeightFraction.toDouble())
        put("animateEnterExit", d.animateEnterExit)
        put("blurBackdropWhenSupported", d.blurBackdropWhenSupported)
        put("closeOnBackdropTap", d.closeOnBackdropTap); put("presetStyle", d.presetStyle)
    }

    private fun serializeSearchUi(s: SearchUiConfig) = JSONObject().apply {
        s.backgroundColorOverride?.let { put("backgroundColorOverride", it) }
        s.textColorOverride?.let { put("textColorOverride", it) }
        s.placeholderColorOverride?.let { put("placeholderColorOverride", it) }
        s.iconColorOverride?.let { put("iconColorOverride", it) }
        s.clearIconColorOverride?.let { put("clearIconColorOverride", it) }
        put("showBorder", s.showBorder)
        s.borderColorOverride?.let { put("borderColorOverride", it) }
        s.focusedBorderColorOverride?.let { put("focusedBorderColorOverride", it) }
        put("borderWidthDp", s.borderWidthDp.toDouble()); put("heightDp", s.heightDp)
        put("cornerRadiusDp", s.cornerRadiusDp); put("shapeStyle", s.shapeStyle.name)
        s.highlightColorOverride?.let { put("highlightColorOverride", it) }
        put("highlightStyle", s.highlightStyle.name)
        put("showRecentSearchChips", s.showRecentSearchChips)
        put("chipRadiusDp", s.chipRadiusDp); put("horizontalPaddingDp", s.horizontalPaddingDp)
        put("textSizeSp", s.textSizeSp.toDouble())
        put("showVoiceOrFilterBadge", s.showVoiceOrFilterBadge)
        put("animateFocusBorder", s.animateFocusBorder); put("compactSearchBar", s.compactSearchBar)
        put("presetStyle", s.presetStyle)
    }

    private fun serializeControls(c: ControlsStyleConfig) = JSONObject().apply {
        c.switchActiveTrackOverride?.let { put("switchActiveTrackOverride", it) }
        c.switchInactiveTrackOverride?.let { put("switchInactiveTrackOverride", it) }
        c.switchActiveThumbOverride?.let { put("switchActiveThumbOverride", it) }
        c.switchInactiveThumbOverride?.let { put("switchInactiveThumbOverride", it) }
        put("switchScale", c.switchScale.toDouble()); put("switchThumbStyle", c.switchThumbStyle.name)
        c.checkboxCheckedOverride?.let { put("checkboxCheckedOverride", it) }
        c.sliderActiveTrackOverride?.let { put("sliderActiveTrackOverride", it) }
        c.sliderThumbOverride?.let { put("sliderThumbOverride", it) }
        put("sliderTrackHeightDp", c.sliderTrackHeightDp); put("sliderThumbSizeDp", c.sliderThumbSizeDp)
        c.progressActiveOverride?.let { put("progressActiveOverride", it) }
        put("progressThicknessDp", c.progressThicknessDp.toDouble())
        put("chipRadiusDp", c.chipRadiusDp); put("hapticFeedbackOnToggle", c.hapticFeedbackOnToggle)
        put("controlMinTouchTargetDp", c.controlMinTouchTargetDp); put("presetStyle", c.presetStyle)
    }

    private fun serializeAnimations(a: AnimationMotionConfig) = JSONObject().apply {
        put("animationsEnabled", a.animationsEnabled); put("reducedMotion", a.reducedMotion)
        put("performanceMode", a.performanceMode)
        put("durationMultiplier", a.durationMultiplier.toDouble())
        put("screenTransitionStyle", a.screenTransitionStyle.name)
        put("tabSwitchAnimation", a.tabSwitchAnimation)
        put("cardExpandAnimation", a.cardExpandAnimation)
        put("buttonPressAnimation", a.buttonPressAnimation)
        put("dialogFadeAnimation", a.dialogFadeAnimation)
        put("rippleEffectEnabled", a.rippleEffectEnabled)
        put("rippleAlpha", a.rippleAlpha.toDouble())
        put("colorMorphAnimation", a.colorMorphAnimation)
        put("disableBlurInPerformanceMode", a.disableBlurInPerformanceMode)
        put("liveThemePreviewTransitionMs", a.liveThemePreviewTransitionMs)
        put("presetStyle", a.presetStyle)
    }

    private fun serializeLayout(l: LayoutSpacingConfig) = JSONObject().apply {
        put("densityMode", l.densityMode.name)
        put("screenPaddingHorizontalDp", l.screenPaddingHorizontalDp)
        put("screenPaddingVerticalDp", l.screenPaddingVerticalDp)
        put("sectionSpacingDp", l.sectionSpacingDp)
        put("itemSpacingDp", l.itemSpacingDp)
        put("flagCardSpacingDp", l.flagCardSpacingDp)
        put("categoryCardSpacingDp", l.categoryCardSpacingDp)
        put("dividerThicknessDp", l.dividerThicknessDp.toDouble())
        put("dividerOpacity", l.dividerOpacity.toDouble())
        put("maxContentWidthDp", l.maxContentWidthDp)
        put("tabletCenterContent", l.tabletCenterContent)
        put("cornerRadiusScale", l.cornerRadiusScale.toDouble())
        put("borderThicknessScale", l.borderThicknessScale.toDouble())
        put("presetStyle", l.presetStyle)
    }

    private fun serializeSystemBars(s: SystemBarConfig) = JSONObject().apply {
        s.statusBarColorOverride?.let { put("statusBarColorOverride", it) }
        s.navigationBarColorOverride?.let { put("navigationBarColorOverride", it) }
        put("matchToolbarColorForStatusBar", s.matchToolbarColorForStatusBar)
        put("matchBottomNavColorForNavBar", s.matchBottomNavColorForNavBar)
        s.lightStatusBarIcons?.let { put("lightStatusBarIcons", it) }
        s.lightNavBarIcons?.let { put("lightNavBarIcons", it) }
        put("transparentStatusBarOverlay", s.transparentStatusBarOverlay)
        put("transparentNavBarOverlay", s.transparentNavBarOverlay)
        put("edgeToEdgeEnabled", s.edgeToEdgeEnabled)
        put("respectDisplayCutout", s.respectDisplayCutout)
        put("respectGestureNavigation", s.respectGestureNavigation)
        put("respectImeInsets", s.respectImeInsets)
        put("followSystemDarkMode", s.followSystemDarkMode)
        put("autoDarkThemeId", s.autoDarkThemeId)
        put("autoLightThemeId", s.autoLightThemeId)
        put("enforceReadableBarIcons", s.enforceReadableBarIcons)
        put("presetStyle", s.presetStyle)
    }

    private fun serializeAccessibility(a: AccessibilityConfig) = JSONObject().apply {
        put("highContrastMode", a.highContrastMode); put("largeTextMode", a.largeTextMode)
        put("extraContrastTextBoost", a.extraContrastTextBoost)
        put("reduceTransparency", a.reduceTransparency); put("reduceBlur", a.reduceBlur)
        put("largerTouchTargets", a.largerTouchTargets); put("touchTargetMinDp", a.touchTargetMinDp)
        put("autoDarkOverlayOnPhoto", a.autoDarkOverlayOnPhoto)
        put("minimumTargetContrastRatio", a.minimumTargetContrastRatio.toDouble())
        put("warnOnLowContrast", a.warnOnLowContrast)
        put("autoFixLowContrastButtons", a.autoFixLowContrastButtons)
        put("boldImportantLabels", a.boldImportantLabels)
        put("showButtonOutlines", a.showButtonOutlines)
        put("preventTextClipping", a.preventTextClipping)
        put("disableDecorativeShadows", a.disableDecorativeShadows)
        put("enforceReadableFlagCodes", a.enforceReadableFlagCodes)
        put("presetStyle", a.presetStyle)
    }

    private fun serializeSettingsUi(s: SettingsUiConfig) = JSONObject().apply {
        put("categoryCardStyle", s.categoryCardStyle.name)
        put("showCategoryIcons", s.showCategoryIcons)
        put("showFeatureCountBadges", s.showFeatureCountBadges)
        put("showSettingPreviews", s.showSettingPreviews)
        put("showSearchBarInAppearance", s.showSearchBarInAppearance)
        put("collapseOtherAccordionsOnExpand", s.collapseOtherAccordionsOnExpand)
        put("groupDividersVisible", s.groupDividersVisible)
        put("compactSettingsRows", s.compactSettingsRows)
        put("highlightModifiedSections", s.highlightModifiedSections)
        put("stickyPreviewBarEnabled", s.stickyPreviewBarEnabled)
        put("stickyApplyBarEnabled", s.stickyApplyBarEnabled)
        put("presetStyle", s.presetStyle)
    }

    private fun serializeAdvanced(a: AdvancedThemeConfig) = JSONObject().apply {
        put("allowScreenSpecificOverrides", a.allowScreenSpecificOverrides)
        put("activeEditTarget", a.activeEditTarget.name)
        put("maxUndoHistoryEntries", a.maxUndoHistoryEntries)
        put("validateJsonOnImportStrict", a.validateJsonOnImportStrict)
        put("customPaletteLabel", a.customPaletteLabel)
        put("exportIncludeScreenOverrides", a.exportIncludeScreenOverrides)
        put("exportIncludeFontMetadata", a.exportIncludeFontMetadata)
        put("exportIncludePhotoTransforms", a.exportIncludePhotoTransforms)
        put("themeSchemaVersion", a.themeSchemaVersion)
    }

    private fun serializePerformance(p: PerformanceStabilityConfig) = JSONObject().apply {
        put("maxBitmapCacheMb", p.maxBitmapCacheMb)
        put("maxBitmapDimensionPx", p.maxBitmapDimensionPx)
        put("maxFontCacheEntries", p.maxFontCacheEntries)
        put("downsampleLargeImages", p.downsampleLargeImages)
        put("decodeOnBackgroundDispatcher", p.decodeOnBackgroundDispatcher)
        put("releaseOldBitmapsOnSwitch", p.releaseOldBitmapsOnSwitch)
        put("skipBlurWhenPerformanceMode", p.skipBlurWhenPerformanceMode)
        put("maxBlurRadiusCap", p.maxBlurRadiusCap.toDouble())
        put("debounceDiskPersistMs", p.debounceDiskPersistMs)
        put("trackThemePerfMetrics", p.trackThemePerfMetrics)
        put("presetProfile", p.presetProfile)
    }

    private fun serializeScreenOverrides(map: Map<AppScreenTarget, ScreenThemeOverride>) = JSONObject().apply {
        map.forEach { (target, ov) ->
            put(target.name, JSONObject().apply {
                put("enabled", ov.enabled)
                ov.backgroundColorOverride?.let { put("backgroundColorOverride", it) }
                ov.cardColorOverride?.let { put("cardColorOverride", it) }
                ov.textPrimaryOverride?.let { put("textPrimaryOverride", it) }
                ov.accentOverride?.let { put("accentOverride", it) }
                ov.photoOverride?.let { put("photoOverride", serializePhoto(it)) }
                ov.cardRadiusOverrideDp?.let { put("cardRadiusOverrideDp", it) }
                ov.screenPaddingHorizontalOverrideDp?.let { put("screenPaddingHorizontalOverrideDp", it) }
                ov.fontScaleOverride?.let { put("fontScaleOverride", it.toDouble()) }
            })
        }
    }

    private fun serializeSchedule(s: ThemeScheduleConfig) = JSONObject().apply {
        put("scheduledAutoSwitchEnabled", s.scheduledAutoSwitchEnabled)
        put("dayStartHour", s.dayStartHour); put("nightStartHour", s.nightStartHour)
        put("dayThemeId", s.dayThemeId); put("nightThemeId", s.nightThemeId)
    }

    fun deserializeThemeConfig(obj: JSONObject): MetaThemeConfig {
        val presetIdStr = obj.optString("presetId", ThemePresetId.DEFAULT_BLACK_WHITE.id)
        val preset = ThemePresetId.entries.firstOrNull { it.id == presetIdStr } ?: ThemePresetId.DEFAULT_BLACK_WHITE
        val default = ThemePresetCatalog.buildPresetConfig(preset)

        val bgObj = obj.optJSONObject("background")
        val bg = if (bgObj != null) {
            val screenPhotos = mutableMapOf<AppScreenTarget, PhotoTransformConfig>()
            bgObj.optJSONObject("screenPhotos")?.let { spObj ->
                spObj.keys().forEach { key ->
                    runCatching { AppScreenTarget.valueOf(key) }.getOrNull()?.let { target ->
                        screenPhotos[target] = deserializePhoto(spObj.optJSONObject(key))
                    }
                }
            }
            val perScreenColors = mutableMapOf<AppScreenTarget, Long>()
            bgObj.optJSONObject("perScreenColors")?.let { scObj ->
                scObj.keys().forEach { key ->
                    runCatching { AppScreenTarget.valueOf(key) }.getOrNull()?.let { target ->
                        perScreenColors[target] = scObj.getLong(key)
                    }
                }
            }
            BackgroundConfig(
                globalPhoto = deserializePhoto(bgObj.optJSONObject("globalPhoto")),
                screenPhotos = screenPhotos,
                perScreenColors = perScreenColors,
                gradientType = enumOrDefault(bgObj.optString("gradientType"), default.background.gradientType),
                gradientColor1 = bgObj.optLong("gradientColor1", default.colors.backgroundColor),
                gradientColor2 = bgObj.optLong("gradientColor2", default.colors.surfaceColor),
                gradientColor3 = bgObj.optLong("gradientColor3", default.colors.cardColor),
                gradientDirection = enumOrDefault(bgObj.optString("gradientDirection"), GradientDirection.VERTICAL),
                gradientIntensity = bgObj.optDouble("gradientIntensity", 0.7).toFloat().coerceIn(0f, 1f),
                presetTag = bgObj.optString("presetTag", default.background.presetTag)
            )
        } else default.background

        val cObj = obj.optJSONObject("colors")
        val dc = default.colors
        val colors = if (cObj != null) {
            ThemeColorConfig(
                primaryColor = cObj.optLong("primaryColor", dc.primaryColor),
                secondaryColor = cObj.optLong("secondaryColor", dc.secondaryColor),
                accentColor = cObj.optLong("accentColor", dc.accentColor),
                backgroundColor = cObj.optLong("backgroundColor", dc.backgroundColor),
                surfaceColor = cObj.optLong("surfaceColor", dc.surfaceColor),
                cardColor = cObj.optLong("cardColor", dc.cardColor),
                dialogColor = cObj.optLong("dialogColor", dc.dialogColor),
                navigationColor = cObj.optLong("navigationColor", dc.navigationColor),
                toolbarColor = cObj.optLong("toolbarColor", dc.toolbarColor),
                selectedItemColor = cObj.optLong("selectedItemColor", dc.selectedItemColor),
                unselectedItemColor = cObj.optLong("unselectedItemColor", dc.unselectedItemColor),
                primaryTextColor = cObj.optLong("primaryTextColor", dc.primaryTextColor),
                secondaryTextColor = cObj.optLong("secondaryTextColor", dc.secondaryTextColor),
                disabledTextColor = cObj.optLong("disabledTextColor", dc.disabledTextColor),
                borderColor = cObj.optLong("borderColor", dc.borderColor),
                dividerColor = cObj.optLong("dividerColor", dc.dividerColor),
                iconColor = cObj.optLong("iconColor", dc.iconColor),
                buttonColor = cObj.optLong("buttonColor", dc.buttonColor),
                switchColor = cObj.optLong("switchColor", dc.switchColor),
                checkboxColor = cObj.optLong("checkboxColor", dc.checkboxColor),
                sliderColor = cObj.optLong("sliderColor", dc.sliderColor),
                progressColor = cObj.optLong("progressColor", dc.progressColor),
                searchHighlightColor = cObj.optLong("searchHighlightColor", dc.searchHighlightColor),
                errorColor = cObj.optLong("errorColor", dc.errorColor),
                successColor = cObj.optLong("successColor", dc.successColor)
            )
        } else dc

        val fObj = obj.optJSONObject("fonts")
        val fonts = if (fObj != null) {
            val slots = mutableMapOf<FontSlot, FontSlotConfig>()
            fObj.optJSONObject("slotConfigs")?.let { sc ->
                sc.keys().forEach { k ->
                    runCatching { FontSlot.valueOf(k) }.getOrNull()?.let { slot ->
                        val v = sc.getJSONObject(k)
                        slots[slot] = FontSlotConfig(
                            fontId = v.optString("fontId", "system_default"),
                            scaleMultiplier = v.optDouble("scaleMultiplier", 1.0).toFloat(),
                            weight = v.optInt("weight", 500),
                            letterSpacingSp = v.optDouble("letterSpacingSp", 0.0).toFloat()
                        )
                    }
                }
            }
            val imported = mutableListOf<RegisteredFontEntry>()
            fObj.optJSONArray("importedFonts")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val path = item.optString("filePath")
                    if (path.isNotBlank() && File(path).exists()) {
                        imported.add(
                            RegisteredFontEntry(
                                id = item.optString("id"),
                                displayName = item.optString("displayName", "Imported Font"),
                                filePath = path,
                                isSystemFont = item.optBoolean("isSystemFont", false),
                                familyCategory = item.optString("familyCategory", "Custom"),
                                isValid = item.optBoolean("isValid", true),
                                addedAtMs = item.optLong("addedAtMs", 0L)
                            )
                        )
                    }
                }
            }
            val favs = mutableSetOf<String>()
            fObj.optJSONArray("favoriteFontIds")?.let { arr -> for (i in 0 until arr.length()) favs.add(arr.getString(i)) }
            val recents = mutableListOf<String>()
            fObj.optJSONArray("recentFontIds")?.let { arr -> for (i in 0 until arr.length()) recents.add(arr.getString(i)) }

            FontThemeConfig(
                activeGlobalFontId = fObj.optString("activeGlobalFontId", "system_default"),
                globalFontScale = fObj.optDouble("globalFontScale", 1.0).toFloat().coerceIn(0.8f, 1.5f),
                headingSizeSp = fObj.optDouble("headingSizeSp", 20.0).toFloat().coerceIn(14f, 30f),
                bodySizeSp = fObj.optDouble("bodySizeSp", 14.0).toFloat().coerceIn(10f, 22f),
                globalFontWeight = fObj.optInt("globalFontWeight", 500).coerceIn(100, 900),
                letterSpacingSp = fObj.optDouble("letterSpacingSp", 0.0).toFloat().coerceIn(-1f, 4f),
                lineHeightMultiplier = fObj.optDouble("lineHeightMultiplier", 1.35).toFloat().coerceIn(1f, 2f),
                textAlignment = enumOrDefault(fObj.optString("textAlignment"), ThemeTextAlignment.START),
                fallbackMonospaceForCodes = fObj.optBoolean("fallbackMonospaceForCodes", true),
                applyHeadingToFlagNames = fObj.optBoolean("applyHeadingToFlagNames", false),
                boldCategoryHeaders = fObj.optBoolean("boldCategoryHeaders", true),
                slotConfigs = slots,
                importedFonts = imported,
                favoriteFontIds = favs,
                recentFontIds = recents
            )
        } else FontThemeConfig()

        val abObj = obj.optJSONObject("appBar")
        val appBar = if (abObj != null) {
            AppBarConfig(
                heightDp = abObj.optInt("heightDp", 56).coerceIn(44, 88),
                backgroundColorOverride = abObj.optNullableLong("backgroundColorOverride"),
                textColorOverride = abObj.optNullableLong("textColorOverride"),
                iconColorOverride = abObj.optNullableLong("iconColorOverride"),
                titleSizeSp = abObj.optDouble("titleSizeSp", 20.0).toFloat(),
                titleWeight = abObj.optInt("titleWeight", 700),
                titleAlign = enumOrDefault(abObj.optString("titleAlign"), AppBarTitleAlign.CENTER),
                showLogoInTitle = abObj.optBoolean("showLogoInTitle", true),
                showSearchIcon = abObj.optBoolean("showSearchIcon", true),
                showSettingsIcon = abObj.optBoolean("showSettingsIcon", true),
                iconOrder = enumOrDefault(abObj.optString("iconOrder"), AppBarIconOrder.SEARCH_LEFT_SETTINGS_RIGHT),
                elevationDp = abObj.optDouble("elevationDp", 0.0).toFloat(),
                showBorder = abObj.optBoolean("showBorder", true),
                borderColorOverride = abObj.optNullableLong("borderColorOverride"),
                showDivider = abObj.optBoolean("showDivider", true),
                transparency = abObj.optDouble("transparency", 1.0).toFloat().coerceIn(0.2f, 1f),
                horizontalPaddingDp = abObj.optInt("horizontalPaddingDp", 8),
                compactMode = abObj.optBoolean("compactMode", false),
                largeHeaderMode = abObj.optBoolean("largeHeaderMode", false),
                stickyToolbar = abObj.optBoolean("stickyToolbar", true),
                scrollBehavior = enumOrDefault(abObj.optString("scrollBehavior"), AppBarScrollBehavior.PINNED),
                animateTitleChange = abObj.optBoolean("animateTitleChange", true),
                hideInScrollFocus = abObj.optBoolean("hideInScrollFocus", false),
                presetStyle = abObj.optString("presetStyle", "Clean AMOLED")
            )
        } else AppBarConfig()

        val bnObj = obj.optJSONObject("bottomNav")
        val bottomNav = if (bnObj != null) {
            BottomNavConfig(
                backgroundColorOverride = bnObj.optNullableLong("backgroundColorOverride"),
                heightDp = bnObj.optInt("heightDp", 56).coerceIn(44, 84),
                iconSizeDp = bnObj.optInt("iconSizeDp", 24).coerceIn(16, 36),
                labelSizeSp = bnObj.optDouble("labelSizeSp", 11.0).toFloat(),
                activeIconColorOverride = bnObj.optNullableLong("activeIconColorOverride"),
                inactiveIconColorOverride = bnObj.optNullableLong("inactiveIconColorOverride"),
                activeLabelColorOverride = bnObj.optNullableLong("activeLabelColorOverride"),
                inactiveLabelColorOverride = bnObj.optNullableLong("inactiveLabelColorOverride"),
                selectedBgColorOverride = bnObj.optNullableLong("selectedBgColorOverride"),
                showTopBorder = bnObj.optBoolean("showTopBorder", true),
                borderColorOverride = bnObj.optNullableLong("borderColorOverride"),
                elevationDp = bnObj.optDouble("elevationDp", 0.0).toFloat(),
                itemHorizontalPaddingDp = bnObj.optInt("itemHorizontalPaddingDp", 14),
                iconLabelSpacingDp = bnObj.optInt("iconLabelSpacingDp", 2),
                showLabels = bnObj.optBoolean("showLabels", true),
                showIcons = bnObj.optBoolean("showIcons", true),
                showActiveIndicator = bnObj.optBoolean("showActiveIndicator", false),
                indicatorShape = enumOrDefault(bnObj.optString("indicatorShape"), NavIndicatorShape.PILL),
                indicatorColorOverride = bnObj.optNullableLong("indicatorColorOverride"),
                transparency = bnObj.optDouble("transparency", 1.0).toFloat().coerceIn(0.2f, 1f),
                animateTabSwitch = bnObj.optBoolean("animateTabSwitch", true),
                compactNavMode = bnObj.optBoolean("compactNavMode", false),
                largeNavMode = bnObj.optBoolean("largeNavMode", false),
                boldSelectedLabel = bnObj.optBoolean("boldSelectedLabel", true),
                presetStyle = bnObj.optString("presetStyle", "AMOLED Minimal")
            )
        } else BottomNavConfig()

        val cardObj = obj.optJSONObject("cards")
        val cards = if (cardObj != null) {
            CardStyleConfig(
                containerStyle = enumOrDefault(cardObj.optString("containerStyle"), CardContainerStyle.FLAT_BORDERED),
                backgroundColorOverride = cardObj.optNullableLong("backgroundColorOverride"),
                showBorder = cardObj.optBoolean("showBorder", true),
                borderColorOverride = cardObj.optNullableLong("borderColorOverride"),
                borderWidthDp = cardObj.optDouble("borderWidthDp", 1.0).toFloat(),
                cornerRadiusDp = cardObj.optInt("cornerRadiusDp", 12),
                innerPaddingDp = cardObj.optInt("innerPaddingDp", 14),
                horizontalMarginDp = cardObj.optInt("horizontalMarginDp", 0),
                verticalSpacingDp = cardObj.optInt("verticalSpacingDp", 10),
                elevationDp = cardObj.optDouble("elevationDp", 0.0).toFloat(),
                shadowIntensity = cardObj.optDouble("shadowIntensity", 0.0).toFloat(),
                transparency = cardObj.optDouble("transparency", 1.0).toFloat().coerceIn(0.2f, 1f),
                minHeightDp = cardObj.optInt("minHeightDp", 52),
                maxWidthDp = cardObj.optInt("maxWidthDp", 840),
                compactDensity = cardObj.optBoolean("compactDensity", false),
                expandedDensity = cardObj.optBoolean("expandedDensity", false),
                showInternalDividers = cardObj.optBoolean("showInternalDividers", true),
                selectedBgColorOverride = cardObj.optNullableLong("selectedBgColorOverride"),
                pressedAlpha = cardObj.optDouble("pressedAlpha", 0.85).toFloat(),
                disabledAlpha = cardObj.optDouble("disabledAlpha", 0.45).toFloat(),
                animateStateChange = cardObj.optBoolean("animateStateChange", true),
                showAccentStrip = cardObj.optBoolean("showAccentStrip", false),
                applyToFlagCards = cardObj.optBoolean("applyToFlagCards", true),
                applyToCategoryCards = cardObj.optBoolean("applyToCategoryCards", true),
                presetStyle = cardObj.optString("presetStyle", "Sharp Dark Card")
            )
        } else CardStyleConfig()

        val btnObj = obj.optJSONObject("buttons")
        val buttons = if (btnObj != null) {
            ButtonStyleConfig(
                defaultVariant = enumOrDefault(btnObj.optString("defaultVariant"), ButtonVisualVariant.FILLED),
                widthMode = enumOrDefault(btnObj.optString("widthMode"), ButtonWidthMode.WRAP),
                backgroundColorOverride = btnObj.optNullableLong("backgroundColorOverride"),
                textColorOverride = btnObj.optNullableLong("textColorOverride"),
                iconColorOverride = btnObj.optNullableLong("iconColorOverride"),
                heightDp = btnObj.optInt("heightDp", 46),
                cornerRadiusDp = btnObj.optInt("cornerRadiusDp", 10),
                showBorder = btnObj.optBoolean("showBorder", true),
                borderColorOverride = btnObj.optNullableLong("borderColorOverride"),
                borderWidthDp = btnObj.optDouble("borderWidthDp", 1.0).toFloat(),
                horizontalPaddingDp = btnObj.optInt("horizontalPaddingDp", 16),
                verticalPaddingDp = btnObj.optInt("verticalPaddingDp", 10),
                textSizeSp = btnObj.optDouble("textSizeSp", 13.5).toFloat(),
                fontWeight = btnObj.optInt("fontWeight", 600),
                elevationDp = btnObj.optDouble("elevationDp", 0.0).toFloat(),
                transparency = btnObj.optDouble("transparency", 1.0).toFloat(),
                pressedScale = btnObj.optDouble("pressedScale", 0.98).toFloat(),
                disabledAlpha = btnObj.optDouble("disabledAlpha", 0.4).toFloat(),
                showLoadingSpinnerOnBusy = btnObj.optBoolean("showLoadingSpinnerOnBusy", true),
                iconSpacingDp = btnObj.optInt("iconSpacingDp", 8),
                uppercaseLabels = btnObj.optBoolean("uppercaseLabels", false),
                animatePress = btnObj.optBoolean("animatePress", true),
                outlinedUseAccentBorder = btnObj.optBoolean("outlinedUseAccentBorder", true),
                textButtonUnderline = btnObj.optBoolean("textButtonUnderline", false),
                presetStyle = btnObj.optString("presetStyle", "Clean Contrast")
            )
        } else ButtonStyleConfig()

        val icoObj = obj.optJSONObject("icons")
        val icons = if (icoObj != null) {
            IconStyleConfig(
                globalSizeDp = icoObj.optInt("globalSizeDp", 22),
                toolbarIconSizeDp = icoObj.optInt("toolbarIconSizeDp", 22),
                navIconSizeDp = icoObj.optInt("navIconSizeDp", 24),
                settingsIconSizeDp = icoObj.optInt("settingsIconSizeDp", 20),
                flagActionIconSizeDp = icoObj.optInt("flagActionIconSizeDp", 18),
                primaryColorOverride = icoObj.optNullableLong("primaryColorOverride"),
                activeColorOverride = icoObj.optNullableLong("activeColorOverride"),
                inactiveColorOverride = icoObj.optNullableLong("inactiveColorOverride"),
                showIconBackground = icoObj.optBoolean("showIconBackground", false),
                iconBgColorOverride = icoObj.optNullableLong("iconBgColorOverride"),
                iconBgShape = enumOrDefault(icoObj.optString("iconBgShape"), IconContainerShape.ROUNDED_SQUARE),
                iconPaddingDp = icoObj.optInt("iconPaddingDp", 6),
                strokeAlpha = icoObj.optDouble("strokeAlpha", 1.0).toFloat(),
                iconAlpha = icoObj.optDouble("iconAlpha", 1.0).toFloat(),
                visualStyle = enumOrDefault(icoObj.optString("visualStyle"), IconVisualStyle.ROUNDED),
                highContrastIcons = icoObj.optBoolean("highContrastIcons", false),
                monochromeIcons = icoObj.optBoolean("monochromeIcons", false),
                centerAlignIcons = icoObj.optBoolean("centerAlignIcons", true),
                labelIconSpacingDp = icoObj.optInt("labelIconSpacingDp", 10),
                animateIconTint = icoObj.optBoolean("animateIconTint", true),
                iconSetPreset = icoObj.optString("iconSetPreset", "MetaTools Crisp"),
                preserveCustomXmlIcons = icoObj.optBoolean("preserveCustomXmlIcons", true),
                accentTintForPrimaryActions = icoObj.optBoolean("accentTintForPrimaryActions", true),
                crispVectorRendering = icoObj.optBoolean("crispVectorRendering", true)
            )
        } else IconStyleConfig()

        val dObj = obj.optJSONObject("dialogs")
        val dialogs = if (dObj != null) {
            DialogSheetConfig(
                backgroundColorOverride = dObj.optNullableLong("backgroundColorOverride"),
                scrimColor = dObj.optLong("scrimColor", 0xFF000000L),
                scrimAlpha = dObj.optDouble("scrimAlpha", 0.72).toFloat(),
                cornerRadiusDp = dObj.optInt("cornerRadiusDp", 16),
                showBorder = dObj.optBoolean("showBorder", true),
                borderColorOverride = dObj.optNullableLong("borderColorOverride"),
                borderWidthDp = dObj.optDouble("borderWidthDp", 1.0).toFloat(),
                paddingDp = dObj.optInt("paddingDp", 20),
                titleSizeSp = dObj.optDouble("titleSizeSp", 18.0).toFloat(),
                bodySizeSp = dObj.optDouble("bodySizeSp", 13.5).toFloat(),
                buttonRowSpacingDp = dObj.optInt("buttonRowSpacingDp", 10),
                elevationDp = dObj.optDouble("elevationDp", 8.0).toFloat(),
                transparency = dObj.optDouble("transparency", 1.0).toFloat(),
                showDragHandle = dObj.optBoolean("showDragHandle", true),
                preferredPosition = enumOrDefault(dObj.optString("preferredPosition"), DialogPositionStyle.CENTER),
                maxWidthDp = dObj.optInt("maxWidthDp", 520),
                maxHeightFraction = dObj.optDouble("maxHeightFraction", 0.86).toFloat(),
                animateEnterExit = dObj.optBoolean("animateEnterExit", true),
                blurBackdropWhenSupported = dObj.optBoolean("blurBackdropWhenSupported", false),
                closeOnBackdropTap = dObj.optBoolean("closeOnBackdropTap", true),
                presetStyle = dObj.optString("presetStyle", "AMOLED Panel")
            )
        } else DialogSheetConfig()

        val suObj = obj.optJSONObject("searchUi")
        val searchUi = if (suObj != null) {
            SearchUiConfig(
                backgroundColorOverride = suObj.optNullableLong("backgroundColorOverride"),
                textColorOverride = suObj.optNullableLong("textColorOverride"),
                placeholderColorOverride = suObj.optNullableLong("placeholderColorOverride"),
                iconColorOverride = suObj.optNullableLong("iconColorOverride"),
                clearIconColorOverride = suObj.optNullableLong("clearIconColorOverride"),
                showBorder = suObj.optBoolean("showBorder", true),
                borderColorOverride = suObj.optNullableLong("borderColorOverride"),
                focusedBorderColorOverride = suObj.optNullableLong("focusedBorderColorOverride"),
                borderWidthDp = suObj.optDouble("borderWidthDp", 1.0).toFloat(),
                heightDp = suObj.optInt("heightDp", 50),
                cornerRadiusDp = suObj.optInt("cornerRadiusDp", 25),
                shapeStyle = enumOrDefault(suObj.optString("shapeStyle"), SearchFieldShape.PILL),
                highlightColorOverride = suObj.optNullableLong("highlightColorOverride"),
                highlightStyle = enumOrDefault(suObj.optString("highlightStyle"), SearchResultHighlightStyle.ACCENT_TINT),
                showRecentSearchChips = suObj.optBoolean("showRecentSearchChips", true),
                chipRadiusDp = suObj.optInt("chipRadiusDp", 16),
                horizontalPaddingDp = suObj.optInt("horizontalPaddingDp", 16),
                textSizeSp = suObj.optDouble("textSizeSp", 14.5).toFloat(),
                showVoiceOrFilterBadge = suObj.optBoolean("showVoiceOrFilterBadge", true),
                animateFocusBorder = suObj.optBoolean("animateFocusBorder", true),
                compactSearchBar = suObj.optBoolean("compactSearchBar", false),
                presetStyle = suObj.optString("presetStyle", "AMOLED Pill")
            )
        } else SearchUiConfig()

        val ctObj = obj.optJSONObject("controls")
        val controls = if (ctObj != null) {
            ControlsStyleConfig(
                switchActiveTrackOverride = ctObj.optNullableLong("switchActiveTrackOverride"),
                switchInactiveTrackOverride = ctObj.optNullableLong("switchInactiveTrackOverride"),
                switchActiveThumbOverride = ctObj.optNullableLong("switchActiveThumbOverride"),
                switchInactiveThumbOverride = ctObj.optNullableLong("switchInactiveThumbOverride"),
                switchScale = ctObj.optDouble("switchScale", 1.0).toFloat(),
                switchThumbStyle = enumOrDefault(ctObj.optString("switchThumbStyle"), SwitchThumbStyle.CIRCLE),
                checkboxCheckedOverride = ctObj.optNullableLong("checkboxCheckedOverride"),
                sliderActiveTrackOverride = ctObj.optNullableLong("sliderActiveTrackOverride"),
                sliderThumbOverride = ctObj.optNullableLong("sliderThumbOverride"),
                sliderTrackHeightDp = ctObj.optInt("sliderTrackHeightDp", 4),
                sliderThumbSizeDp = ctObj.optInt("sliderThumbSizeDp", 18),
                progressActiveOverride = ctObj.optNullableLong("progressActiveOverride"),
                progressThicknessDp = ctObj.optDouble("progressThicknessDp", 4.0).toFloat(),
                chipRadiusDp = ctObj.optInt("chipRadiusDp", 10),
                hapticFeedbackOnToggle = ctObj.optBoolean("hapticFeedbackOnToggle", true),
                controlMinTouchTargetDp = ctObj.optInt("controlMinTouchTargetDp", 48),
                presetStyle = ctObj.optString("presetStyle", "Tactile Crisp")
            )
        } else ControlsStyleConfig()

        val anObj = obj.optJSONObject("animations")
        val animations = if (anObj != null) {
            AnimationMotionConfig(
                animationsEnabled = anObj.optBoolean("animationsEnabled", true),
                reducedMotion = anObj.optBoolean("reducedMotion", false),
                performanceMode = anObj.optBoolean("performanceMode", false),
                durationMultiplier = anObj.optDouble("durationMultiplier", 1.0).toFloat(),
                screenTransitionStyle = enumOrDefault(anObj.optString("screenTransitionStyle"), TransitionMotionStyle.SMOOTH_FADE),
                tabSwitchAnimation = anObj.optBoolean("tabSwitchAnimation", true),
                cardExpandAnimation = anObj.optBoolean("cardExpandAnimation", true),
                buttonPressAnimation = anObj.optBoolean("buttonPressAnimation", true),
                dialogFadeAnimation = anObj.optBoolean("dialogFadeAnimation", true),
                rippleEffectEnabled = anObj.optBoolean("rippleEffectEnabled", true),
                rippleAlpha = anObj.optDouble("rippleAlpha", 0.2).toFloat(),
                colorMorphAnimation = anObj.optBoolean("colorMorphAnimation", true),
                disableBlurInPerformanceMode = anObj.optBoolean("disableBlurInPerformanceMode", true),
                liveThemePreviewTransitionMs = anObj.optInt("liveThemePreviewTransitionMs", 180),
                presetStyle = anObj.optString("presetStyle", "Balanced Crisp")
            )
        } else AnimationMotionConfig()

        val lObj = obj.optJSONObject("layout")
        val layout = if (lObj != null) {
            LayoutSpacingConfig(
                densityMode = enumOrDefault(lObj.optString("densityMode"), LayoutDensityMode.STANDARD),
                screenPaddingHorizontalDp = lObj.optInt("screenPaddingHorizontalDp", 16),
                screenPaddingVerticalDp = lObj.optInt("screenPaddingVerticalDp", 12),
                sectionSpacingDp = lObj.optInt("sectionSpacingDp", 16),
                itemSpacingDp = lObj.optInt("itemSpacingDp", 10),
                flagCardSpacingDp = lObj.optInt("flagCardSpacingDp", 8),
                categoryCardSpacingDp = lObj.optInt("categoryCardSpacingDp", 10),
                dividerThicknessDp = lObj.optDouble("dividerThicknessDp", 1.0).toFloat(),
                dividerOpacity = lObj.optDouble("dividerOpacity", 1.0).toFloat(),
                maxContentWidthDp = lObj.optInt("maxContentWidthDp", 720),
                tabletCenterContent = lObj.optBoolean("tabletCenterContent", true),
                cornerRadiusScale = lObj.optDouble("cornerRadiusScale", 1.0).toFloat(),
                borderThicknessScale = lObj.optDouble("borderThicknessScale", 1.0).toFloat(),
                presetStyle = lObj.optString("presetStyle", "Material 8dp Grid")
            )
        } else LayoutSpacingConfig()

        val sbObj = obj.optJSONObject("systemBars")
        val systemBars = if (sbObj != null) {
            SystemBarConfig(
                statusBarColorOverride = sbObj.optNullableLong("statusBarColorOverride"),
                navigationBarColorOverride = sbObj.optNullableLong("navigationBarColorOverride"),
                matchToolbarColorForStatusBar = sbObj.optBoolean("matchToolbarColorForStatusBar", true),
                matchBottomNavColorForNavBar = sbObj.optBoolean("matchBottomNavColorForNavBar", true),
                lightStatusBarIcons = sbObj.optNullableBoolean("lightStatusBarIcons"),
                lightNavBarIcons = sbObj.optNullableBoolean("lightNavBarIcons"),
                transparentStatusBarOverlay = sbObj.optBoolean("transparentStatusBarOverlay", false),
                transparentNavBarOverlay = sbObj.optBoolean("transparentNavBarOverlay", false),
                edgeToEdgeEnabled = sbObj.optBoolean("edgeToEdgeEnabled", true),
                respectDisplayCutout = sbObj.optBoolean("respectDisplayCutout", true),
                respectGestureNavigation = sbObj.optBoolean("respectGestureNavigation", true),
                respectImeInsets = sbObj.optBoolean("respectImeInsets", true),
                followSystemDarkMode = sbObj.optBoolean("followSystemDarkMode", false),
                autoDarkThemeId = sbObj.optString("autoDarkThemeId", ThemePresetId.DEFAULT_BLACK_WHITE.id),
                autoLightThemeId = sbObj.optString("autoLightThemeId", ThemePresetId.MINIMAL_WHITE.id),
                enforceReadableBarIcons = sbObj.optBoolean("enforceReadableBarIcons", true),
                presetStyle = sbObj.optString("presetStyle", "True Black System Bars")
            )
        } else SystemBarConfig()

        val acObj = obj.optJSONObject("accessibility")
        val accessibility = if (acObj != null) {
            AccessibilityConfig(
                highContrastMode = acObj.optBoolean("highContrastMode", false),
                largeTextMode = acObj.optBoolean("largeTextMode", false),
                extraContrastTextBoost = acObj.optBoolean("extraContrastTextBoost", false),
                reduceTransparency = acObj.optBoolean("reduceTransparency", false),
                reduceBlur = acObj.optBoolean("reduceBlur", false),
                largerTouchTargets = acObj.optBoolean("largerTouchTargets", false),
                touchTargetMinDp = acObj.optInt("touchTargetMinDp", 48),
                autoDarkOverlayOnPhoto = acObj.optBoolean("autoDarkOverlayOnPhoto", true),
                minimumTargetContrastRatio = acObj.optDouble("minimumTargetContrastRatio", 4.5).toFloat(),
                warnOnLowContrast = acObj.optBoolean("warnOnLowContrast", true),
                autoFixLowContrastButtons = acObj.optBoolean("autoFixLowContrastButtons", false),
                boldImportantLabels = acObj.optBoolean("boldImportantLabels", false),
                showButtonOutlines = acObj.optBoolean("showButtonOutlines", false),
                preventTextClipping = acObj.optBoolean("preventTextClipping", true),
                disableDecorativeShadows = acObj.optBoolean("disableDecorativeShadows", true),
                enforceReadableFlagCodes = acObj.optBoolean("enforceReadableFlagCodes", true),
                presetStyle = acObj.optString("presetStyle", "Standard WCAG AA")
            )
        } else default.accessibility

        val stObj = obj.optJSONObject("settingsUi")
        val settingsUi = if (stObj != null) {
            SettingsUiConfig(
                categoryCardStyle = enumOrDefault(stObj.optString("categoryCardStyle"), CardContainerStyle.FLAT_BORDERED),
                showCategoryIcons = stObj.optBoolean("showCategoryIcons", true),
                showFeatureCountBadges = stObj.optBoolean("showFeatureCountBadges", true),
                showSettingPreviews = stObj.optBoolean("showSettingPreviews", true),
                showSearchBarInAppearance = stObj.optBoolean("showSearchBarInAppearance", true),
                collapseOtherAccordionsOnExpand = stObj.optBoolean("collapseOtherAccordionsOnExpand", false),
                groupDividersVisible = stObj.optBoolean("groupDividersVisible", true),
                compactSettingsRows = stObj.optBoolean("compactSettingsRows", false),
                highlightModifiedSections = stObj.optBoolean("highlightModifiedSections", true),
                stickyPreviewBarEnabled = stObj.optBoolean("stickyPreviewBarEnabled", true),
                stickyApplyBarEnabled = stObj.optBoolean("stickyApplyBarEnabled", true),
                presetStyle = stObj.optString("presetStyle", "Clean Inspector")
            )
        } else SettingsUiConfig()

        val advObj = obj.optJSONObject("advanced")
        val advanced = if (advObj != null) {
            AdvancedThemeConfig(
                allowScreenSpecificOverrides = advObj.optBoolean("allowScreenSpecificOverrides", true),
                activeEditTarget = enumOrDefault(advObj.optString("activeEditTarget"), AppScreenTarget.GLOBAL),
                maxUndoHistoryEntries = advObj.optInt("maxUndoHistoryEntries", 25),
                validateJsonOnImportStrict = advObj.optBoolean("validateJsonOnImportStrict", true),
                customPaletteLabel = advObj.optString("customPaletteLabel", preset.displayName),
                exportIncludeScreenOverrides = advObj.optBoolean("exportIncludeScreenOverrides", true),
                exportIncludeFontMetadata = advObj.optBoolean("exportIncludeFontMetadata", true),
                exportIncludePhotoTransforms = advObj.optBoolean("exportIncludePhotoTransforms", true)
            )
        } else AdvancedThemeConfig()

        val pObj = obj.optJSONObject("performance")
        val performance = if (pObj != null) {
            PerformanceStabilityConfig(
                maxBitmapCacheMb = pObj.optInt("maxBitmapCacheMb", 24).coerceIn(4, 64),
                maxBitmapDimensionPx = pObj.optInt("maxBitmapDimensionPx", 1440).coerceIn(480, 2048),
                maxFontCacheEntries = pObj.optInt("maxFontCacheEntries", 24).coerceIn(8, 64),
                downsampleLargeImages = pObj.optBoolean("downsampleLargeImages", true),
                decodeOnBackgroundDispatcher = pObj.optBoolean("decodeOnBackgroundDispatcher", true),
                releaseOldBitmapsOnSwitch = pObj.optBoolean("releaseOldBitmapsOnSwitch", true),
                skipBlurWhenPerformanceMode = pObj.optBoolean("skipBlurWhenPerformanceMode", true),
                maxBlurRadiusCap = pObj.optDouble("maxBlurRadiusCap", 20.0).toFloat(),
                debounceDiskPersistMs = pObj.optLong("debounceDiskPersistMs", 350L),
                trackThemePerfMetrics = pObj.optBoolean("trackThemePerfMetrics", true),
                presetProfile = pObj.optString("presetProfile", "Balanced Zero-Lag")
            )
        } else PerformanceStabilityConfig()

        val overridesMap = mutableMapOf<AppScreenTarget, ScreenThemeOverride>()
        obj.optJSONObject("screenOverrides")?.let { ovObj ->
            ovObj.keys().forEach { key ->
                runCatching { AppScreenTarget.valueOf(key) }.getOrNull()?.let { target ->
                    val v = ovObj.getJSONObject(key)
                    overridesMap[target] = ScreenThemeOverride(
                        enabled = v.optBoolean("enabled", false),
                        backgroundColorOverride = v.optNullableLong("backgroundColorOverride"),
                        cardColorOverride = v.optNullableLong("cardColorOverride"),
                        textPrimaryOverride = v.optNullableLong("textPrimaryOverride"),
                        accentOverride = v.optNullableLong("accentOverride"),
                        photoOverride = if (v.has("photoOverride")) deserializePhoto(v.optJSONObject("photoOverride")) else null,
                        cardRadiusOverrideDp = if (v.has("cardRadiusOverrideDp")) v.optInt("cardRadiusOverrideDp") else null,
                        screenPaddingHorizontalOverrideDp = if (v.has("screenPaddingHorizontalOverrideDp")) v.optInt("screenPaddingHorizontalOverrideDp") else null,
                        fontScaleOverride = if (v.has("fontScaleOverride")) v.optDouble("fontScaleOverride").toFloat() else null
                    )
                }
            }
        }

        val schObj = obj.optJSONObject("schedule")
        val schedule = if (schObj != null) {
            ThemeScheduleConfig(
                scheduledAutoSwitchEnabled = schObj.optBoolean("scheduledAutoSwitchEnabled", false),
                dayStartHour = schObj.optInt("dayStartHour", 7).coerceIn(0, 23),
                nightStartHour = schObj.optInt("nightStartHour", 19).coerceIn(0, 23),
                dayThemeId = schObj.optString("dayThemeId", ThemePresetId.MINIMAL_WHITE.id),
                nightThemeId = schObj.optString("nightThemeId", ThemePresetId.DEFAULT_BLACK_WHITE.id)
            )
        } else ThemeScheduleConfig()

        return MetaThemeConfig(
            presetId = preset,
            themeName = obj.optString("themeName", preset.displayName),
            isLightTheme = obj.optBoolean("isLightTheme", preset.isLight),
            background = bg,
            colors = colors,
            fonts = fonts,
            appBar = appBar,
            bottomNav = bottomNav,
            cards = cards,
            buttons = buttons,
            icons = icons,
            dialogs = dialogs,
            searchUi = searchUi,
            controls = controls,
            animations = animations,
            layout = layout,
            systemBars = systemBars,
            accessibility = accessibility,
            settingsUi = settingsUi,
            advanced = advanced,
            performance = performance,
            screenOverrides = overridesMap,
            schedule = schedule
        )
    }

    private fun JSONObject.optNullableLong(key: String): Long? =
        if (has(key) && !isNull(key)) optLong(key) else null

    private fun JSONObject.optNullableBoolean(key: String): Boolean? =
        if (has(key) && !isNull(key)) optBoolean(key) else null

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, fallback: T): T {
        if (raw.isNullOrBlank()) return fallback
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }

    // endregion
}
