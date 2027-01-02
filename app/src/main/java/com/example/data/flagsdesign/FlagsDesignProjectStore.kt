package com.example.data.flagsdesign

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Atomic JSON storage for Flags Design projects, autosave session recovery,
 * custom templates, favorite/recent gallery photos, saved/recent colors, and imported fonts.
 * Strictly app-private; never modifies or deletes original gallery photos.
 */
object FlagsDesignProjectStore {

    private const val PROJECTS_FILE = "flags_design_projects.json"
    private const val RECOVERY_FILE = "flags_design_autosave_recovery.json"
    private const val PREFS_FILE = "flags_design_prefs.json"

    data class EditorPrefs(
        val favoritePhotoUris: Set<String> = emptySet(),
        val recentlyUsedPhotoUris: List<String> = emptyList(),
        val recentColors: List<Long> = listOf(0xFF00E676L, 0xFFFFFFFFL, 0xFF161618L, 0xFFE1306CL, 0xFF38BDF8L, 0xFFF59E0BL),
        val savedColors: List<Long> = listOf(0xFF00E676L, 0xFF00A854L, 0xFFE1306CL, 0xFF833AB4L),
        val favoriteFontIds: Set<String> = emptySet(),
        val recentFontIds: List<String> = listOf("modern_sans", "bold_sans", "mono_bold"),
        val customFonts: List<FdFontDescriptor> = emptyList(),
        val favoriteTemplateIds: Set<String> = emptySet(),
        val customBackgrounds: List<FdBackgroundState> = emptyList()
    )

    private fun projectsFile(ctx: Context) = File(ctx.filesDir, PROJECTS_FILE)
    private fun recoveryFile(ctx: Context) = File(ctx.filesDir, RECOVERY_FILE)
    private fun prefsFile(ctx: Context) = File(ctx.filesDir, PREFS_FILE)
    private fun fontsDir(ctx: Context) = File(ctx.filesDir, "flags_design_fonts").apply { mkdirs() }

    fun loadProjects(context: Context): List<FdProject> {
        val f = projectsFile(context)
        if (!f.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(f.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    add(projectFromJson(arr.getJSONObject(i)))
                }
            }.sortedByDescending { it.updatedAtMs }
        }.getOrDefault(emptyList())
    }

    fun saveProjects(context: Context, projects: List<FdProject>) {
        val arr = JSONArray()
        projects.forEach { arr.put(projectToJson(it)) }
        atomicWrite(projectsFile(context), arr.toString(2))
    }

    fun upsertProject(context: Context, project: FdProject): List<FdProject> {
        val updated = project.copy(updatedAtMs = System.currentTimeMillis())
        val existing = loadProjects(context).filterNot { it.id == updated.id }
        val next = (listOf(updated) + existing).sortedByDescending { it.updatedAtMs }
        saveProjects(context, next)
        return next
    }

    fun deleteProject(context: Context, projectId: String): List<FdProject> {
        val next = loadProjects(context).filterNot { it.id == projectId }
        saveProjects(context, next)
        return next
    }

    fun saveRecoverySnapshot(context: Context, project: FdProject) {
        atomicWrite(recoveryFile(context), projectToJson(project).toString())
    }

    fun loadRecoverySnapshot(context: Context): FdProject? {
        val f = recoveryFile(context)
        if (!f.exists()) return null
        return runCatching { projectFromJson(JSONObject(f.readText(Charsets.UTF_8))) }.getOrNull()
    }

    fun clearRecoverySnapshot(context: Context) {
        runCatching { recoveryFile(context).delete() }
    }

    fun loadPrefs(context: Context): EditorPrefs {
        val f = prefsFile(context)
        if (!f.exists()) return EditorPrefs()
        return runCatching {
            val j = JSONObject(f.readText(Charsets.UTF_8))
            EditorPrefs(
                favoritePhotoUris = j.optStringSet("favoritePhotoUris"),
                recentlyUsedPhotoUris = j.optStringList("recentlyUsedPhotoUris"),
                recentColors = j.optLongList("recentColors").ifEmpty { EditorPrefs().recentColors },
                savedColors = j.optLongList("savedColors").ifEmpty { EditorPrefs().savedColors },
                favoriteFontIds = j.optStringSet("favoriteFontIds"),
                recentFontIds = j.optStringList("recentFontIds").ifEmpty { EditorPrefs().recentFontIds },
                customFonts = j.optJSONArray("customFonts")?.let { arr ->
                    buildList {
                        for (i in 0 until arr.length()) {
                            val fj = arr.getJSONObject(i)
                            val path = fj.optString("customFilePath").takeIf { it.isNotBlank() }
                            if (path != null && File(path).exists()) {
                                add(
                                    FdFontDescriptor(
                                        id = fj.getString("id"),
                                        displayName = fj.getString("displayName"),
                                        category = "Imported",
                                        isCustomImported = true,
                                        customFilePath = path
                                    )
                                )
                            }
                        }
                    }
                }.orEmpty(),
                favoriteTemplateIds = j.optStringSet("favoriteTemplateIds")
            )
        }.getOrDefault(EditorPrefs())
    }

    fun savePrefs(context: Context, prefs: EditorPrefs) {
        val j = JSONObject().apply {
            put("favoritePhotoUris", JSONArray(prefs.favoritePhotoUris.sorted()))
            put("recentlyUsedPhotoUris", JSONArray(prefs.recentlyUsedPhotoUris.take(40)))
            put("recentColors", JSONArray(prefs.recentColors.take(18)))
            put("savedColors", JSONArray(prefs.savedColors.take(36)))
            put("favoriteFontIds", JSONArray(prefs.favoriteFontIds.sorted()))
            put("recentFontIds", JSONArray(prefs.recentFontIds.take(16)))
            put("favoriteTemplateIds", JSONArray(prefs.favoriteTemplateIds.sorted()))
            put("customFonts", JSONArray().apply {
                prefs.customFonts.forEach { f ->
                    put(JSONObject().apply {
                        put("id", f.id)
                        put("displayName", f.displayName)
                        put("customFilePath", f.customFilePath ?: "")
                    })
                }
            })
        }
        atomicWrite(prefsFile(context), j.toString(2))
    }

    /**
     * Validates and copies a user-selected TTF/OTF font file into private app storage.
     */
    fun importCustomFont(context: Context, uri: Uri): Result<FdFontDescriptor> = runCatching {
        val displayName = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (c.moveToFirst() && idx >= 0) c.getString(idx) else null
        } ?: "CustomFont.ttf"

        val ext = displayName.substringAfterLast('.', "").lowercase()
        require(ext == "ttf" || ext == "otf") { "Only .ttf and .otf font files are supported." }

        val target = File(fontsDir(context), "${UUID.randomUUID()}.$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        } ?: error("Unable to read font file.")

        // Validate real Typeface load before accepting
        val tf = android.graphics.Typeface.createFromFile(target)
        if (tf == null) {
            target.delete()
            error("Invalid or corrupted font file.")
        }

        val cleanName = displayName.substringBeforeLast('.').replace('_', ' ').trim().ifBlank { "Custom Font" }
        val desc = FdFontDescriptor(
            id = "custom_${target.nameWithoutExtension}",
            displayName = cleanName,
            category = "Imported",
            isCustomImported = true,
            customFilePath = target.absolutePath
        )
        val prefs = loadPrefs(context)
        savePrefs(context, prefs.copy(customFonts = listOf(desc) + prefs.customFonts))
        desc
    }

    // --- Serialization ---

    fun projectToJson(p: FdProject): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("name", p.name)
        put("createdAtMs", p.createdAtMs)
        put("updatedAtMs", p.updatedAtMs)
        put("favorite", p.favorite)
        put("isTemplate", p.isTemplate)
        put("templateCategory", p.templateCategory)
        put("tags", JSONArray(p.tags))
        put("savedColors", JSONArray(p.savedColors))
        put("canvas", JSONObject().apply {
            put("widthPx", p.canvas.widthPx)
            put("heightPx", p.canvas.heightPx)
            put("presetId", p.canvas.presetId)
            put("showGrid", p.canvas.showGrid)
            put("showRulers", p.canvas.showRulers)
            put("showGuides", p.canvas.showGuides)
            put("enableSnapping", p.canvas.enableSnapping)
            put("transparentBackground", p.canvas.transparentBackground)
        })
        put("background", JSONObject().apply {
            put("type", p.background.type.name)
            put("solidColorHex", p.background.solidColorHex)
            put("gradientType", p.background.gradientType.name)
            put("gradientAngleDeg", p.background.gradientAngleDeg.toDouble())
            put("gradientCenterX", p.background.gradientCenterX.toDouble())
            put("gradientCenterY", p.background.gradientCenterY.toDouble())
            put("gradientIntensity", p.background.gradientIntensity.toDouble())
            put("builtInPatternId", p.background.builtInPatternId)
            put("imageUri", p.background.imageUri ?: "")
            put("fitMode", p.background.fitMode.name)
            put("crop", cropToJson(p.background.crop))
            put("zoom", p.background.zoom.toDouble())
            put("panX", p.background.panX.toDouble())
            put("panY", p.background.panY.toDouble())
            put("rotationDeg", p.background.rotationDeg.toDouble())
            put("flipH", p.background.flipH)
            put("flipV", p.background.flipV)
            put("opacity", p.background.opacity.toDouble())
            put("locked", p.background.locked)
            put("adjustments", adjustmentsToJson(p.background.adjustments))
            put("gradientStops", JSONArray().apply {
                p.background.gradientStops.forEach { st ->
                    put(JSONObject().apply {
                        put("colorHex", st.colorHex)
                        put("position", st.position.toDouble())
                    })
                }
            })
        })
        put("layers", JSONArray().apply {
            p.layers.forEach { put(layerToJson(it)) }
        })
    }

    fun projectFromJson(j: JSONObject): FdProject {
        val cj = j.optJSONObject("canvas") ?: JSONObject()
        val bj = j.optJSONObject("background") ?: JSONObject()
        val stopsArr = bj.optJSONArray("gradientStops")
        val stops = if (stopsArr != null && stopsArr.length() >= 2) {
            buildList {
                for (i in 0 until stopsArr.length()) {
                    val s = stopsArr.getJSONObject(i)
                    add(FdGradientStop(s.optLong("colorHex", 0xFF101216L), s.optDouble("position", i.toDouble() / (stopsArr.length() - 1).coerceAtLeast(1)).toFloat()))
                }
            }
        } else FdBackgroundState().gradientStops

        val layersArr = j.optJSONArray("layers") ?: JSONArray()
        val layers = buildList {
            for (i in 0 until layersArr.length()) {
                add(layerFromJson(layersArr.getJSONObject(i)))
            }
        }

        return FdProject(
            id = j.optString("id", UUID.randomUUID().toString()),
            name = j.optString("name", "Untitled Flag Design"),
            createdAtMs = j.optLong("createdAtMs", System.currentTimeMillis()),
            updatedAtMs = j.optLong("updatedAtMs", System.currentTimeMillis()),
            favorite = j.optBoolean("favorite", false),
            isTemplate = j.optBoolean("isTemplate", false),
            templateCategory = j.optString("templateCategory", "Custom"),
            tags = j.optStringList("tags"),
            savedColors = j.optLongList("savedColors"),
            canvas = FdCanvasConfig(
                widthPx = cj.optInt("widthPx", 1080).coerceIn(200, 4096),
                heightPx = cj.optInt("heightPx", 1350).coerceIn(200, 4096),
                presetId = cj.optString("presetId", CanvasAspectPreset.PORTRAIT_4_5.id),
                showGrid = cj.optBoolean("showGrid", false),
                showRulers = cj.optBoolean("showRulers", false),
                showGuides = cj.optBoolean("showGuides", true),
                enableSnapping = cj.optBoolean("enableSnapping", true),
                transparentBackground = cj.optBoolean("transparentBackground", false)
            ),
            background = FdBackgroundState(
                type = enumOrDefault(bj.optString("type"), FdBackgroundType.GRADIENT),
                solidColorHex = bj.optLong("solidColorHex", 0xFF101216L),
                gradientType = enumOrDefault(bj.optString("gradientType"), FdGradientType.LINEAR),
                gradientAngleDeg = bj.optDouble("gradientAngleDeg", 135.0).toFloat(),
                gradientCenterX = bj.optDouble("gradientCenterX", 0.5).toFloat(),
                gradientCenterY = bj.optDouble("gradientCenterY", 0.5).toFloat(),
                gradientIntensity = bj.optDouble("gradientIntensity", 1.0).toFloat(),
                gradientStops = stops,
                builtInPatternId = bj.optString("builtInPatternId", "mesh_dark_emerald"),
                imageUri = bj.optString("imageUri").takeIf { it.isNotBlank() },
                fitMode = enumOrDefault(bj.optString("fitMode"), FdFitMode.FILL),
                crop = bj.optJSONObject("crop")?.let(::cropFromJson) ?: FdCropRect(),
                zoom = bj.optDouble("zoom", 1.0).toFloat().coerceIn(0.2f, 5f),
                panX = bj.optDouble("panX", 0.0).toFloat(),
                panY = bj.optDouble("panY", 0.0).toFloat(),
                rotationDeg = bj.optDouble("rotationDeg", 0.0).toFloat(),
                flipH = bj.optBoolean("flipH", false),
                flipV = bj.optBoolean("flipV", false),
                opacity = bj.optDouble("opacity", 1.0).toFloat().coerceIn(0f, 1f),
                locked = bj.optBoolean("locked", false),
                adjustments = bj.optJSONObject("adjustments")?.let(::adjustmentsFromJson) ?: FdImageAdjustments()
            ),
            layers = layers
        )
    }

    private fun layerToJson(l: FdLayer): JSONObject = JSONObject().apply {
        put("id", l.id)
        put("name", l.name)
        put("type", l.type.name)
        put("visible", l.visible)
        put("locked", l.locked)
        put("opacity", l.opacity.toDouble())
        put("x", l.x.toDouble())
        put("y", l.y.toDouble())
        put("widthRatio", l.widthRatio.toDouble())
        put("heightRatio", l.heightRatio.toDouble())
        put("rotationDeg", l.rotationDeg.toDouble())
        put("flipH", l.flipH)
        put("flipV", l.flipV)
        put("groupId", l.groupId ?: "")
        put("imageUri", l.imageUri ?: "")
        put("imageIntrinsicAspect", l.imageIntrinsicAspect.toDouble())
        put("crop", cropToJson(l.crop))
        put("maskShape", l.maskShape.name)
        put("maskRotationDeg", l.maskRotationDeg.toDouble())
        put("cornerRadius", JSONObject().apply {
            put("uniformDp", l.cornerRadius.uniformDp.toDouble())
            put("independent", l.cornerRadius.independent)
            put("topLeftDp", l.cornerRadius.topLeftDp.toDouble())
            put("topRightDp", l.cornerRadius.topRightDp.toDouble())
            put("bottomRightDp", l.cornerRadius.bottomRightDp.toDouble())
            put("bottomLeftDp", l.cornerRadius.bottomLeftDp.toDouble())
        })
        put("border", JSONObject().apply {
            val b = l.border
            put("enabled", b.enabled)
            put("style", b.style.name)
            put("position", b.position.name)
            put("colorHex", b.colorHex)
            put("gradientColor2Hex", b.gradientColor2Hex)
            put("gradientColor3Hex", b.gradientColor3Hex)
            put("thicknessDp", b.thicknessDp.toDouble())
            put("opacity", b.opacity.toDouble())
            put("blurDp", b.blurDp.toDouble())
            put("glowIntensity", b.glowIntensity.toDouble())
            put("glowSpreadDp", b.glowSpreadDp.toDouble())
            put("glowColorHex", b.glowColorHex)
            put("innerGlow", b.innerGlow)
            put("outerGlow", b.outerGlow)
            put("shadowIntensity", b.shadowIntensity.toDouble())
            put("shadowDistanceDp", b.shadowDistanceDp.toDouble())
            put("shadowAngleDeg", b.shadowAngleDeg.toDouble())
            put("shadowBlurDp", b.shadowBlurDp.toDouble())
            put("shadowColorHex", b.shadowColorHex)
        })
        put("adjustments", adjustmentsToJson(l.adjustments))
        l.textStyle?.let { t ->
            put("textStyle", JSONObject().apply {
                put("text", t.text)
                put("fontId", t.fontId)
                put("fontSizeSp", t.fontSizeSp.toDouble())
                put("isBold", t.isBold)
                put("isItalic", t.isItalic)
                put("isUnderline", t.isUnderline)
                put("isStrikethrough", t.isStrikethrough)
                put("colorHex", t.colorHex)
                put("gradientEnabled", t.gradientEnabled)
                put("gradientColor2Hex", t.gradientColor2Hex)
                put("letterSpacing", t.letterSpacing.toDouble())
                put("wordSpacing", t.wordSpacing.toDouble())
                put("lineHeight", t.lineHeight.toDouble())
                put("alignment", t.alignment.name)
                put("bgEnabled", t.bgEnabled)
                put("bgColorHex", t.bgColorHex)
                put("bgPaddingDp", t.bgPaddingDp.toDouble())
                put("bgRadiusDp", t.bgRadiusDp.toDouble())
                put("borderEnabled", t.borderEnabled)
                put("borderColorHex", t.borderColorHex)
                put("borderWidthDp", t.borderWidthDp.toDouble())
                put("shadowEnabled", t.shadowEnabled)
                put("shadowColorHex", t.shadowColorHex)
                put("shadowBlurDp", t.shadowBlurDp.toDouble())
                put("shadowOffsetY", t.shadowOffsetY.toDouble())
                put("glowEnabled", t.glowEnabled)
                put("glowColorHex", t.glowColorHex)
                put("glowIntensity", t.glowIntensity.toDouble())
                put("outlineEnabled", t.outlineEnabled)
                put("outlineColorHex", t.outlineColorHex)
                put("outlineWidthDp", t.outlineWidthDp.toDouble())
                put("curvedAmount", t.curvedAmount.toDouble())
            })
        }
        l.shapeKind?.let { put("shapeKind", it.name) }
        put("shapeColorHex", l.shapeColorHex)
        put("shapeSecondaryColorHex", l.shapeSecondaryColorHex)
        if (l.strokes.isNotEmpty()) {
            put("strokes", JSONArray().apply {
                l.strokes.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
                        put("brushType", s.brushType.name)
                        put("colorHex", s.colorHex)
                        put("sizeDp", s.sizeDp.toDouble())
                        put("opacity", s.opacity.toDouble())
                        put("hardness", s.hardness.toDouble())
                        put("smoothing", s.smoothing.toDouble())
                        put("spacing", s.spacing.toDouble())
                        put("points", JSONArray().apply {
                            s.points.forEach { pt ->
                                put(JSONArray().put(pt.x.toDouble()).put(pt.y.toDouble()))
                            }
                        })
                    })
                }
            })
        }
    }

    private fun layerFromJson(j: JSONObject): FdLayer {
        val cr = j.optJSONObject("cornerRadius") ?: JSONObject()
        val br = j.optJSONObject("border") ?: JSONObject()
        val ts = j.optJSONObject("textStyle")
        val stArr = j.optJSONArray("strokes")
        return FdLayer(
            id = j.optString("id", UUID.randomUUID().toString()),
            name = j.optString("name", "Layer"),
            type = enumOrDefault(j.optString("type"), FdLayerType.IMAGE_OVERLAY),
            visible = j.optBoolean("visible", true),
            locked = j.optBoolean("locked", false),
            opacity = j.optDouble("opacity", 1.0).toFloat().coerceIn(0f, 1f),
            x = j.optDouble("x", 0.5).toFloat(),
            y = j.optDouble("y", 0.5).toFloat(),
            widthRatio = j.optDouble("widthRatio", 0.55).toFloat().coerceIn(0.05f, 3f),
            heightRatio = j.optDouble("heightRatio", 0.35).toFloat().coerceIn(0.02f, 3f),
            rotationDeg = j.optDouble("rotationDeg", 0.0).toFloat(),
            flipH = j.optBoolean("flipH", false),
            flipV = j.optBoolean("flipV", false),
            groupId = j.optString("groupId").takeIf { it.isNotBlank() },
            imageUri = j.optString("imageUri").takeIf { it.isNotBlank() },
            imageIntrinsicAspect = j.optDouble("imageIntrinsicAspect", 1.0).toFloat().coerceIn(0.1f, 10f),
            crop = j.optJSONObject("crop")?.let(::cropFromJson) ?: FdCropRect(),
            maskShape = enumOrDefault(j.optString("maskShape"), FdMaskShape.ROUNDED_RECT),
            maskRotationDeg = j.optDouble("maskRotationDeg", 0.0).toFloat(),
            cornerRadius = FdCornerRadiusConfig(
                uniformDp = cr.optDouble("uniformDp", 16.0).toFloat(),
                independent = cr.optBoolean("independent", false),
                topLeftDp = cr.optDouble("topLeftDp", 16.0).toFloat(),
                topRightDp = cr.optDouble("topRightDp", 16.0).toFloat(),
                bottomRightDp = cr.optDouble("bottomRightDp", 16.0).toFloat(),
                bottomLeftDp = cr.optDouble("bottomLeftDp", 16.0).toFloat()
            ),
            border = FdBorderConfig(
                enabled = br.optBoolean("enabled", false),
                style = enumOrDefault(br.optString("style"), FdBorderStyle.SOLID),
                position = enumOrDefault(br.optString("position"), FdBorderPosition.OUTSIDE),
                colorHex = br.optLong("colorHex", 0xFF00E676L),
                gradientColor2Hex = br.optLong("gradientColor2Hex", 0xFF3B82F6L),
                gradientColor3Hex = br.optLong("gradientColor3Hex", 0xFFE1306CL),
                thicknessDp = br.optDouble("thicknessDp", 3.0).toFloat(),
                opacity = br.optDouble("opacity", 1.0).toFloat(),
                blurDp = br.optDouble("blurDp", 0.0).toFloat(),
                glowIntensity = br.optDouble("glowIntensity", 0.0).toFloat(),
                glowSpreadDp = br.optDouble("glowSpreadDp", 8.0).toFloat(),
                glowColorHex = br.optLong("glowColorHex", 0xFF00E676L),
                innerGlow = br.optBoolean("innerGlow", false),
                outerGlow = br.optBoolean("outerGlow", true),
                shadowIntensity = br.optDouble("shadowIntensity", 0.0).toFloat(),
                shadowDistanceDp = br.optDouble("shadowDistanceDp", 6.0).toFloat(),
                shadowAngleDeg = br.optDouble("shadowAngleDeg", 90.0).toFloat(),
                shadowBlurDp = br.optDouble("shadowBlurDp", 12.0).toFloat(),
                shadowColorHex = br.optLong("shadowColorHex", 0xAA000000L)
            ),
            adjustments = j.optJSONObject("adjustments")?.let(::adjustmentsFromJson) ?: FdImageAdjustments(),
            textStyle = ts?.let { t ->
                FdTextStyle(
                    text = t.optString("text", ""),
                    fontId = t.optString("fontId", "modern_sans"),
                    fontSizeSp = t.optDouble("fontSizeSp", 28.0).toFloat(),
                    isBold = t.optBoolean("isBold", true),
                    isItalic = t.optBoolean("isItalic", false),
                    isUnderline = t.optBoolean("isUnderline", false),
                    isStrikethrough = t.optBoolean("isStrikethrough", false),
                    colorHex = t.optLong("colorHex", 0xFFFFFFFFL),
                    gradientEnabled = t.optBoolean("gradientEnabled", false),
                    gradientColor2Hex = t.optLong("gradientColor2Hex", 0xFF00E676L),
                    letterSpacing = t.optDouble("letterSpacing", 0.0).toFloat(),
                    wordSpacing = t.optDouble("wordSpacing", 0.0).toFloat(),
                    lineHeight = t.optDouble("lineHeight", 1.2).toFloat(),
                    alignment = enumOrDefault(t.optString("alignment"), FdTextAlignment.CENTER),
                    bgEnabled = t.optBoolean("bgEnabled", false),
                    bgColorHex = t.optLong("bgColorHex", 0xCC161618L),
                    bgPaddingDp = t.optDouble("bgPaddingDp", 10.0).toFloat(),
                    bgRadiusDp = t.optDouble("bgRadiusDp", 10.0).toFloat(),
                    borderEnabled = t.optBoolean("borderEnabled", false),
                    borderColorHex = t.optLong("borderColorHex", 0xFF00E676L),
                    borderWidthDp = t.optDouble("borderWidthDp", 1.5).toFloat(),
                    shadowEnabled = t.optBoolean("shadowEnabled", false),
                    shadowColorHex = t.optLong("shadowColorHex", 0xAA000000L),
                    shadowBlurDp = t.optDouble("shadowBlurDp", 8.0).toFloat(),
                    shadowOffsetY = t.optDouble("shadowOffsetY", 3.0).toFloat(),
                    glowEnabled = t.optBoolean("glowEnabled", false),
                    glowColorHex = t.optLong("glowColorHex", 0xFF00E676L),
                    glowIntensity = t.optDouble("glowIntensity", 0.6).toFloat(),
                    outlineEnabled = t.optBoolean("outlineEnabled", false),
                    outlineColorHex = t.optLong("outlineColorHex", 0xFF000000L),
                    outlineWidthDp = t.optDouble("outlineWidthDp", 2.0).toFloat(),
                    curvedAmount = t.optDouble("curvedAmount", 0.0).toFloat()
                )
            },
            shapeKind = j.optString("shapeKind").takeIf { it.isNotBlank() }?.let { enumOrDefault(it, FdShapeElementKind.ROUNDED_RECT) },
            shapeColorHex = j.optLong("shapeColorHex", 0xFF00E676L),
            shapeSecondaryColorHex = j.optLong("shapeSecondaryColorHex", 0xFF1E293BL),
            strokes = if (stArr != null) {
                buildList {
                    for (i in 0 until stArr.length()) {
                        val s = stArr.getJSONObject(i)
                        val pArr = s.optJSONArray("points") ?: JSONArray()
                        val pts = buildList {
                            for (k in 0 until pArr.length()) {
                                val pair = pArr.optJSONArray(k) ?: continue
                                add(FdStrokePoint(pair.optDouble(0, 0.0).toFloat(), pair.optDouble(1, 0.0).toFloat()))
                            }
                        }
                        add(
                            FdStroke(
                                id = s.optString("id", UUID.randomUUID().toString()),
                                brushType = enumOrDefault(s.optString("brushType"), FdBrushType.FREEHAND),
                                colorHex = s.optLong("colorHex", 0xFF00E676L),
                                sizeDp = s.optDouble("sizeDp", 6.0).toFloat(),
                                opacity = s.optDouble("opacity", 1.0).toFloat(),
                                hardness = s.optDouble("hardness", 0.8).toFloat(),
                                smoothing = s.optDouble("smoothing", 0.5).toFloat(),
                                spacing = s.optDouble("spacing", 0.1).toFloat(),
                                points = pts
                            )
                        )
                    }
                }
            } else emptyList()
        )
    }

    private fun cropToJson(c: FdCropRect) = JSONObject().apply {
        put("left", c.left.toDouble())
        put("top", c.top.toDouble())
        put("right", c.right.toDouble())
        put("bottom", c.bottom.toDouble())
        put("ratioMode", c.ratioMode.name)
    }

    private fun cropFromJson(j: JSONObject) = FdCropRect(
        left = j.optDouble("left", 0.0).toFloat(),
        top = j.optDouble("top", 0.0).toFloat(),
        right = j.optDouble("right", 1.0).toFloat(),
        bottom = j.optDouble("bottom", 1.0).toFloat(),
        ratioMode = enumOrDefault(j.optString("ratioMode"), FdCropRatio.FREE)
    ).normalized()

    private fun adjustmentsToJson(a: FdImageAdjustments) = JSONObject().apply {
        put("brightness", a.brightness.toDouble())
        put("contrast", a.contrast.toDouble())
        put("saturation", a.saturation.toDouble())
        put("exposure", a.exposure.toDouble())
        put("highlights", a.highlights.toDouble())
        put("shadows", a.shadows.toDouble())
        put("temperature", a.temperature.toDouble())
        put("tint", a.tint.toDouble())
        put("sharpness", a.sharpness.toDouble())
        put("clarity", a.clarity.toDouble())
        put("fade", a.fade.toDouble())
        put("vibrance", a.vibrance.toDouble())
        put("hue", a.hue.toDouble())
        put("gamma", a.gamma.toDouble())
        put("blur", a.blur.toDouble())
        put("vignette", a.vignette.toDouble())
        put("grain", a.grain.toDouble())
        put("noise", a.noise.toDouble())
        put("redBalance", a.redBalance.toDouble())
        put("greenBalance", a.greenBalance.toDouble())
        put("blueBalance", a.blueBalance.toDouble())
        put("overlayColorHex", a.overlayColorHex)
        put("overlayOpacity", a.overlayOpacity.toDouble())
        put("effectPreset", a.effectPreset.name)
    }

    private fun adjustmentsFromJson(j: JSONObject) = FdImageAdjustments(
        brightness = j.optDouble("brightness", 0.0).toFloat(),
        contrast = j.optDouble("contrast", 1.0).toFloat(),
        saturation = j.optDouble("saturation", 1.0).toFloat(),
        exposure = j.optDouble("exposure", 0.0).toFloat(),
        highlights = j.optDouble("highlights", 0.0).toFloat(),
        shadows = j.optDouble("shadows", 0.0).toFloat(),
        temperature = j.optDouble("temperature", 0.0).toFloat(),
        tint = j.optDouble("tint", 0.0).toFloat(),
        sharpness = j.optDouble("sharpness", 0.0).toFloat(),
        clarity = j.optDouble("clarity", 0.0).toFloat(),
        fade = j.optDouble("fade", 0.0).toFloat(),
        vibrance = j.optDouble("vibrance", 0.0).toFloat(),
        hue = j.optDouble("hue", 0.0).toFloat(),
        gamma = j.optDouble("gamma", 1.0).toFloat(),
        blur = j.optDouble("blur", 0.0).toFloat(),
        vignette = j.optDouble("vignette", 0.0).toFloat(),
        grain = j.optDouble("grain", 0.0).toFloat(),
        noise = j.optDouble("noise", 0.0).toFloat(),
        redBalance = j.optDouble("redBalance", 1.0).toFloat(),
        greenBalance = j.optDouble("greenBalance", 1.0).toFloat(),
        blueBalance = j.optDouble("blueBalance", 1.0).toFloat(),
        overlayColorHex = j.optLong("overlayColorHex", 0L),
        overlayOpacity = j.optDouble("overlayOpacity", 0.0).toFloat(),
        effectPreset = enumOrDefault(j.optString("effectPreset"), FdEffectPreset.NONE)
    )

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T =
        runCatching { enumValueOf<T>(name ?: "") }.getOrDefault(default)

    private fun atomicWrite(target: File, text: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        runCatching {
            tmp.writeText(text, Charsets.UTF_8)
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        }
    }

    private fun JSONObject.optStringSet(key: String): Set<String> {
        val arr = optJSONArray(key) ?: return emptySet()
        return buildSet {
            for (i in 0 until arr.length()) arr.optString(i)?.takeIf { it.isNotBlank() }?.let(::add)
        }
    }

    private fun JSONObject.optStringList(key: String): List<String> {
        val arr = optJSONArray(key) ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) arr.optString(i)?.takeIf { it.isNotBlank() }?.let(::add)
        }
    }

    private fun JSONObject.optLongList(key: String): List<Long> {
        val arr = optJSONArray(key) ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) add(arr.optLong(i))
        }
    }
}
