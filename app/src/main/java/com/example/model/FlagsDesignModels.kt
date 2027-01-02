package com.example.model

import java.util.UUID

/**
 * Complete non-destructive data model for MetaTools Flags Design Studio.
 * Original gallery images are never overwritten or deleted; every transformation,
 * crop, filter, border, mask, text, shape, and brush stroke is stored cleanly
 * inside editable project JSON.
 */

enum class CanvasAspectPreset(
    val id: String,
    val label: String,
    val widthPx: Int,
    val heightPx: Int,
    val ratioLabel: String
) {
    SQUARE_1_1("1_1", "1:1 Square", 1080, 1080, "1:1"),
    PORTRAIT_4_5("4_5", "4:5 IG Post", 1080, 1350, "4:5"),
    PORTRAIT_3_4("3_4", "3:4 Portrait", 1080, 1440, "3:4"),
    STORY_9_16("9_16", "9:16 Story", 1080, 1920, "9:16"),
    LANDSCAPE_16_9("16_9", "16:9 Wide", 1920, 1080, "16:9"),
    LANDSCAPE_3_2("3_2", "3:2 Photo", 1620, 1080, "3:2"),
    PORTRAIT_2_3("2_3", "2:3 Poster", 1080, 1620, "2:3"),
    CUSTOM("custom", "Custom", 1080, 1350, "Custom")
}

enum class CanvasResizeMode(val label: String) {
    FIT("Fit Content"),
    FILL("Fill & Center"),
    PRESERVE_POSITIONS("Keep Positions")
}

data class FdCanvasConfig(
    val widthPx: Int = 1080,
    val heightPx: Int = 1350,
    val presetId: String = CanvasAspectPreset.PORTRAIT_4_5.id,
    val showGrid: Boolean = false,
    val showRulers: Boolean = false,
    val showGuides: Boolean = true,
    val enableSnapping: Boolean = true,
    val transparentBackground: Boolean = false,
    val previewScale: Float = 1.0f
) {
    val aspectRatio: Float
        get() = (widthPx.coerceAtLeast(1).toFloat() / heightPx.coerceAtLeast(1).toFloat())
}

enum class FdBackgroundType(val label: String) {
    SOLID("Solid"),
    GRADIENT("Gradient"),
    GALLERY("Photo"),
    BUILTIN("Collection")
}

enum class FdGradientType(val label: String) {
    LINEAR("Linear"),
    RADIAL("Radial"),
    SWEEP("Sweep")
}

data class FdGradientStop(
    val colorHex: Long,
    val position: Float = 0f // 0f..1f
)

enum class FdFitMode(val label: String) {
    FILL("Fill"),
    FIT("Fit"),
    STRETCH("Stretch"),
    CENTER("Center")
}

enum class FdCropRatio(val label: String, val ratio: Float?) {
    FREE("Free", null),
    ORIGINAL("Original", null),
    SQUARE("1:1", 1f),
    PORTRAIT_4_5("4:5", 4f / 5f),
    PORTRAIT_3_4("3:4", 3f / 4f),
    STORY_9_16("9:16", 9f / 16f),
    LANDSCAPE_16_9("16:9", 16f / 9f),
    LANDSCAPE_3_2("3:2", 3f / 2f)
}

data class FdCropRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f,
    val ratioMode: FdCropRatio = FdCropRatio.FREE
) {
    fun normalized(): FdCropRect {
        val l = left.coerceIn(0f, 0.95f)
        val t = top.coerceIn(0f, 0.95f)
        val r = right.coerceIn(l + 0.05f, 1f)
        val b = bottom.coerceIn(t + 0.05f, 1f)
        return copy(left = l, top = t, right = r, bottom = b)
    }
    val isDefault: Boolean get() = left <= 0.001f && top <= 0.001f && right >= 0.999f && bottom >= 0.999f
}

enum class FdEffectPreset(val label: String) {
    NONE("Original"),
    BLACK_WHITE("B&W"),
    GRAYSCALE("Grayscale"),
    SEPIA("Sepia"),
    VINTAGE("Vintage"),
    SOFT_FOCUS("Soft Focus"),
    VIVID("Vivid"),
    NOIR("Noir"),
    COOL_TONE("Cool"),
    WARM_GLOW("Warm")
}

data class FdImageAdjustments(
    val brightness: Float = 0f,      // -1f..1f
    val contrast: Float = 1f,        // 0.2f..2.2f
    val saturation: Float = 1f,      // 0f..2.5f
    val exposure: Float = 0f,        // -1f..1f
    val highlights: Float = 0f,      // -1f..1f
    val shadows: Float = 0f,         // -1f..1f
    val temperature: Float = 0f,     // -1f..1f
    val tint: Float = 0f,            // -1f..1f
    val sharpness: Float = 0f,       // 0f..1f
    val clarity: Float = 0f,         // 0f..1f
    val fade: Float = 0f,            // 0f..1f
    val vibrance: Float = 0f,        // -1f..1f
    val hue: Float = 0f,             // -180f..180f
    val gamma: Float = 1f,           // 0.4f..2.2f
    val blur: Float = 0f,            // 0f..25f
    val vignette: Float = 0f,        // 0f..1f
    val grain: Float = 0f,           // 0f..1f
    val noise: Float = 0f,           // 0f..1f
    val redBalance: Float = 1f,      // 0.4f..1.6f
    val greenBalance: Float = 1f,    // 0.4f..1.6f
    val blueBalance: Float = 1f,     // 0.4f..1.6f
    val overlayColorHex: Long = 0x00000000L,
    val overlayOpacity: Float = 0f,  // 0f..1f
    val effectPreset: FdEffectPreset = FdEffectPreset.NONE
) {
    val isDefault: Boolean
        get() = effectPreset == FdEffectPreset.NONE &&
            brightness == 0f && contrast == 1f && saturation == 1f &&
            exposure == 0f && highlights == 0f && shadows == 0f &&
            temperature == 0f && tint == 0f && sharpness == 0f &&
            clarity == 0f && fade == 0f && vibrance == 0f &&
            hue == 0f && gamma == 1f && blur == 0f &&
            vignette == 0f && grain == 0f && noise == 0f &&
            redBalance == 1f && greenBalance == 1f && blueBalance == 1f &&
            overlayOpacity == 0f
}

data class FdBackgroundState(
    val type: FdBackgroundType = FdBackgroundType.GRADIENT,
    val solidColorHex: Long = 0xFF101216L,
    val gradientType: FdGradientType = FdGradientType.LINEAR,
    val gradientAngleDeg: Float = 135f,
    val gradientCenterX: Float = 0.5f,
    val gradientCenterY: Float = 0.5f,
    val gradientStops: List<FdGradientStop> = listOf(
        FdGradientStop(0xFF0E141BL, 0f),
        FdGradientStop(0xFF18222CL, 0.5f),
        FdGradientStop(0xFF0E2A22L, 1f)
    ),
    val gradientIntensity: Float = 1f,
    val builtInPatternId: String = "mesh_dark_emerald",
    val imageUri: String? = null,
    val fitMode: FdFitMode = FdFitMode.FILL,
    val crop: FdCropRect = FdCropRect(),
    val zoom: Float = 1f,
    val panX: Float = 0f,
    val panY: Float = 0f,
    val rotationDeg: Float = 0f,
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val opacity: Float = 1f,
    val locked: Boolean = false,
    val adjustments: FdImageAdjustments = FdImageAdjustments()
)

enum class FdMaskCategory(val label: String) {
    BASIC("Basic"),
    DECORATIVE("Decorative"),
    MODERN("Modern"),
    SPECIAL("Special Masks")
}

enum class FdMaskShape(
    val id: String,
    val label: String,
    val category: FdMaskCategory
) {
    // Basic
    SQUARE("square", "Square", FdMaskCategory.BASIC),
    ROUNDED_RECT("rounded_rect", "Rounded", FdMaskCategory.BASIC),
    CIRCLE("circle", "Circle", FdMaskCategory.BASIC),
    OVAL("oval", "Oval", FdMaskCategory.BASIC),
    TRIANGLE("triangle", "Triangle", FdMaskCategory.BASIC),
    DIAMOND("diamond", "Diamond", FdMaskCategory.BASIC),
    PENTAGON("pentagon", "Pentagon", FdMaskCategory.BASIC),
    HEXAGON("hexagon", "Hexagon", FdMaskCategory.BASIC),
    OCTAGON("octagon", "Octagon", FdMaskCategory.BASIC),

    // Decorative
    HEART("heart", "Heart", FdMaskCategory.DECORATIVE),
    STAR("star", "Star", FdMaskCategory.DECORATIVE),
    ROUNDED_STAR("rounded_star", "Soft Star", FdMaskCategory.DECORATIVE),
    CLOUD("cloud", "Cloud", FdMaskCategory.DECORATIVE),
    FLOWER("flower", "Flower", FdMaskCategory.DECORATIVE),
    SHIELD("shield", "Shield", FdMaskCategory.DECORATIVE),
    BADGE("badge", "Badge", FdMaskCategory.DECORATIVE),
    SPEECH_BUBBLE("speech_bubble", "Bubble", FdMaskCategory.DECORATIVE),
    RIBBON("ribbon", "Ribbon", FdMaskCategory.DECORATIVE),
    TICKET("ticket", "Ticket", FdMaskCategory.DECORATIVE),
    ARCH("arch", "Arch", FdMaskCategory.DECORATIVE),
    CAPSULE("capsule", "Capsule", FdMaskCategory.DECORATIVE),
    CROSS("cross", "Cross", FdMaskCategory.DECORATIVE),

    // Modern
    BLOB("blob", "Blob", FdMaskCategory.MODERN),
    WAVE("wave", "Wave", FdMaskCategory.MODERN),
    ORGANIC("organic", "Organic", FdMaskCategory.MODERN),
    SLANTED_RECT("slanted_rect", "Slanted", FdMaskCategory.MODERN),
    PARALLELOGRAM("parallelogram", "Parallel", FdMaskCategory.MODERN),
    TRAPEZOID("trapezoid", "Trapezoid", FdMaskCategory.MODERN),

    // Special Masks
    CIRCLE_FRAME("circle_frame", "Circle Frame", FdMaskCategory.SPECIAL),
    RING("ring", "Ring", FdMaskCategory.SPECIAL),
    HALF_CIRCLE("half_circle", "Half Circle", FdMaskCategory.SPECIAL),
    QUARTER_CIRCLE("quarter_circle", "Quarter", FdMaskCategory.SPECIAL),
    ROUNDED_TRIANGLE("rounded_triangle", "Soft Tri", FdMaskCategory.SPECIAL),
    ROUNDED_DIAMOND("rounded_diamond", "Soft Dia", FdMaskCategory.SPECIAL)
}

enum class FdBorderStyle(val label: String) {
    SOLID("Solid"),
    DASHED("Dashed"),
    DOTTED("Dotted"),
    DOUBLE("Double"),
    GRADIENT("Gradient"),
    NEON("Neon"),
    GLOW("Glow"),
    SOFT("Soft"),
    SHADOW("Shadow"),
    INNER("Inner"),
    OUTER("Outer"),
    MULTI_COLOR("Multi-Color")
}

enum class FdBorderPosition(val label: String) {
    CENTER("Center"),
    INSIDE("Inside"),
    OUTSIDE("Outside")
}

data class FdBorderConfig(
    val enabled: Boolean = false,
    val style: FdBorderStyle = FdBorderStyle.SOLID,
    val position: FdBorderPosition = FdBorderPosition.OUTSIDE,
    val colorHex: Long = 0xFF00E676L,
    val gradientColor2Hex: Long = 0xFF3B82F6L,
    val gradientColor3Hex: Long = 0xFFE1306CL,
    val thicknessDp: Float = 3f,     // 0f..40f
    val opacity: Float = 1f,         // 0f..1f
    val blurDp: Float = 0f,          // 0f..20f
    val glowIntensity: Float = 0f,   // 0f..1f
    val glowSpreadDp: Float = 8f,    // 0f..40f
    val glowColorHex: Long = 0xFF00E676L,
    val innerGlow: Boolean = false,
    val outerGlow: Boolean = true,
    val shadowIntensity: Float = 0f, // 0f..1f
    val shadowDistanceDp: Float = 6f,
    val shadowAngleDeg: Float = 90f,
    val shadowBlurDp: Float = 12f,
    val shadowColorHex: Long = 0xAA000000L
)

data class FdCornerRadiusConfig(
    val uniformDp: Float = 16f,
    val independent: Boolean = false,
    val topLeftDp: Float = 16f,
    val topRightDp: Float = 16f,
    val bottomRightDp: Float = 16f,
    val bottomLeftDp: Float = 16f
) {
    fun effectiveRadii(maxAllowedPx: Float, scale: Float): FloatArray {
        val tl = ((if (independent) topLeftDp else uniformDp) * scale).coerceIn(0f, maxAllowedPx)
        val tr = ((if (independent) topRightDp else uniformDp) * scale).coerceIn(0f, maxAllowedPx)
        val br = ((if (independent) bottomRightDp else uniformDp) * scale).coerceIn(0f, maxAllowedPx)
        val bl = ((if (independent) bottomLeftDp else uniformDp) * scale).coerceIn(0f, maxAllowedPx)
        return floatArrayOf(tl, tl, tr, tr, br, br, bl, bl)
    }
}

enum class FdLayerType(val label: String) {
    IMAGE_OVERLAY("Image"),
    TEXT("Text"),
    SHAPE_ELEMENT("Element"),
    DRAWING("Drawing")
}

enum class FdTextAlignment(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

data class FdTextStyle(
    val text: String = "New Flag Update",
    val fontId: String = "modern_sans",
    val fontSizeSp: Float = 28f,
    val isBold: Boolean = true,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val isStrikethrough: Boolean = false,
    val colorHex: Long = 0xFFFFFFFFL,
    val gradientEnabled: Boolean = false,
    val gradientColor2Hex: Long = 0xFF00E676L,
    val letterSpacing: Float = 0f,
    val wordSpacing: Float = 0f,
    val lineHeight: Float = 1.2f,
    val alignment: FdTextAlignment = FdTextAlignment.CENTER,
    val bgEnabled: Boolean = false,
    val bgColorHex: Long = 0xCC161618L,
    val bgPaddingDp: Float = 10f,
    val bgRadiusDp: Float = 10f,
    val borderEnabled: Boolean = false,
    val borderColorHex: Long = 0xFF00E676L,
    val borderWidthDp: Float = 1.5f,
    val shadowEnabled: Boolean = false,
    val shadowColorHex: Long = 0xAA000000L,
    val shadowBlurDp: Float = 8f,
    val shadowOffsetY: Float = 3f,
    val glowEnabled: Boolean = false,
    val glowColorHex: Long = 0xFF00E676L,
    val glowIntensity: Float = 0.6f,
    val outlineEnabled: Boolean = false,
    val outlineColorHex: Long = 0xFF000000L,
    val outlineWidthDp: Float = 2f,
    val curvedAmount: Float = 0f // -1f..1f
)

enum class FdBrushType(val label: String) {
    FREEHAND("Brush"),
    SOFT("Soft"),
    HARD("Hard"),
    PENCIL("Pencil"),
    MARKER("Marker"),
    HIGHLIGHTER("Highlighter"),
    CALLIGRAPHY("Calligraphy"),
    NEON("Neon"),
    GLOW("Glow"),
    ERASER("Eraser"),
    DOTTED("Dotted"),
    DASHED("Dashed"),
    PIXEL("Pixel")
}

data class FdStrokePoint(
    val x: Float, // normalized 0..1 on canvas
    val y: Float
)

data class FdStroke(
    val id: String = UUID.randomUUID().toString(),
    val brushType: FdBrushType = FdBrushType.FREEHAND,
    val colorHex: Long = 0xFF00E676L,
    val sizeDp: Float = 6f,
    val opacity: Float = 1f,
    val hardness: Float = 0.8f,
    val smoothing: Float = 0.5f,
    val spacing: Float = 0.1f,
    val points: List<FdStrokePoint> = emptyList()
)

enum class FdShapeElementKind(val label: String, val category: String) {
    RECTANGLE("Rectangle", "Basic"),
    ROUNDED_RECT("Card Box", "Basic"),
    CIRCLE("Circle", "Basic"),
    LINE("Line", "Lines"),
    ARROW("Arrow", "Lines"),
    DIVIDER("Divider", "Lines"),
    FRAME("Frame", "Borders"),
    BADGE("Badge Pill", "Labels"),
    LABEL("Tag Label", "Labels"),
    BANNER("Banner", "Labels"),
    RIBBON("Ribbon", "Labels"),
    CALLOUT("Callout", "Labels"),
    STAR("Star", "Decorative"),
    HEART("Heart", "Decorative"),
    SHIELD("Shield", "Decorative"),
    DIAMOND("Diamond", "Geometric"),
    HEXAGON("Hexagon", "Geometric"),
    DOT_GRID("Dot Grid", "Geometric")
}

data class FdLayer(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val type: FdLayerType,
    val visible: Boolean = true,
    val locked: Boolean = false,
    val opacity: Float = 1f,
    // Normalized center position on canvas (0..1)
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    // Relative size against canvas width
    val widthRatio: Float = 0.55f,
    val heightRatio: Float = 0.35f,
    val rotationDeg: Float = 0f,
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val groupId: String? = null,
    // Image overlay fields
    val imageUri: String? = null,
    val imageIntrinsicAspect: Float = 1f,
    val crop: FdCropRect = FdCropRect(),
    val cornerRadius: FdCornerRadiusConfig = FdCornerRadiusConfig(),
    val maskShape: FdMaskShape = FdMaskShape.ROUNDED_RECT,
    val maskRotationDeg: Float = 0f,
    val border: FdBorderConfig = FdBorderConfig(),
    val adjustments: FdImageAdjustments = FdImageAdjustments(),
    // Text fields
    val textStyle: FdTextStyle? = null,
    // Shape / element fields
    val shapeKind: FdShapeElementKind? = null,
    val shapeColorHex: Long = 0xFF00E676L,
    val shapeSecondaryColorHex: Long = 0xFF1E293BL,
    // Drawing fields
    val strokes: List<FdStroke> = emptyList()
)

data class FdProject(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Untitled Flag Design",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val favorite: Boolean = false,
    val isTemplate: Boolean = false,
    val templateCategory: String = "Custom",
    val tags: List<String> = emptyList(),
    val canvas: FdCanvasConfig = FdCanvasConfig(),
    val background: FdBackgroundState = FdBackgroundState(),
    val layers: List<FdLayer> = emptyList(),
    val savedColors: List<Long> = emptyList()
)

data class FdGalleryPhoto(
    val id: Long,
    val uri: String,
    val displayName: String,
    val folderName: String,
    val dateAddedSec: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val mimeType: String,
    val isScreenshot: Boolean = false,
    val isDownload: Boolean = false,
    val isCamera: Boolean = false,
    val isEdited: Boolean = false
)

enum class FdGalleryFilter(val label: String) {
    ALL("All Photos"),
    RECENT("Recent"),
    ALBUMS("Albums"),
    FOLDERS("Folders"),
    FAVORITES("Favorites"),
    SCREENSHOTS("Screenshots"),
    DOWNLOADS("Downloads"),
    CAMERA("Camera"),
    EDITED("Edited"),
    RECENTLY_USED("Used")
}

enum class FdGallerySort(val label: String) {
    DATE_DESC("Newest"),
    DATE_ASC("Oldest"),
    NAME_ASC("Name A–Z"),
    SIZE_DESC("Largest"),
    RESOLUTION_DESC("Resolution")
}

enum class FdEditorTool(val label: String) {
    BACKGROUND("Background"),
    CANVAS("Canvas"),
    OVERLAY("Overlay"),
    CORNER("Radius"),
    BORDER("Border"),
    MASK("Shape"),
    TEXT("Text"),
    BRUSH("Brush"),
    ELEMENTS("Elements"),
    CROP("Crop"),
    ADJUST("Adjust"),
    EFFECTS("Effects"),
    LAYERS("Layers")
}

enum class FdExportFormat(val label: String, val ext: String, val mimeType: String, val supportsTransparency: Boolean, val supportsQuality: Boolean) {
    PNG("PNG", "png", "image/png", true, false),
    JPEG("JPG", "jpg", "image/jpeg", false, true),
    WEBP("WebP", "webp", "image/webp", true, true),
    HEIC("HEIC", "heic", "image/heic", false, true),
    PDF("PDF", "pdf", "application/pdf", false, true)
}

enum class FdExportQualityPreset(val label: String, val quality: Int, val scaleFactor: Float) {
    STANDARD("Standard", 78, 0.75f),
    HIGH("High", 90, 1.0f),
    VERY_HIGH("Very High", 96, 1.25f),
    MAX("Maximum", 100, 1.5f),
    CUSTOM("Custom", 92, 1.0f)
}

enum class FdPdfPageSize(val label: String, val widthPt: Int, val heightPt: Int) {
    FIT_CANVAS("Match Canvas", 0, 0),
    A4("A4", 595, 842),
    LETTER("US Letter", 612, 792)
}

data class FdExportConfig(
    val format: FdExportFormat = FdExportFormat.PNG,
    val qualityPreset: FdExportQualityPreset = FdExportQualityPreset.HIGH,
    val customQuality: Int = 92,
    val widthPx: Int = 1080,
    val heightPx: Int = 1350,
    val preserveTransparency: Boolean = false,
    val pdfPageSize: FdPdfPageSize = FdPdfPageSize.FIT_CANVAS,
    val pdfLandscape: Boolean = false,
    val fileName: String = "flags_design"
)

data class FdFontDescriptor(
    val id: String,
    val displayName: String,
    val category: String,
    val sampleText: String = "MetaConfig Flags",
    val isCustomImported: Boolean = false,
    val customFilePath: String? = null,
    val systemFamily: String = "sans-serif",
    val forceBold: Boolean = false,
    val forceItalic: Boolean = false
)

data class FdBuiltInBackground(
    val id: String,
    val title: String,
    val category: String,
    val type: FdBackgroundType,
    val solidHex: Long = 0xFF101216L,
    val gradientType: FdGradientType = FdGradientType.LINEAR,
    val angleDeg: Float = 135f,
    val stops: List<FdGradientStop> = emptyList(),
    val patternId: String = "none"
)

data class FdBorderPreset(
    val id: String,
    val name: String,
    val config: FdBorderConfig
)

data class FdTextPreset(
    val id: String,
    val name: String,
    val style: FdTextStyle
)

data class FdColorPalette(
    val id: String,
    val name: String,
    val colors: List<Long>
)
