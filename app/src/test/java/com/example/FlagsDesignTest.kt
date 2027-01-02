package com.example

import android.content.Context
import android.graphics.RectF
import androidx.test.core.app.ApplicationProvider
import com.example.data.flagsdesign.FlagsDesignCatalog
import com.example.data.flagsdesign.FlagsDesignGalleryRepository
import com.example.data.flagsdesign.FlagsDesignProjectStore
import com.example.data.flagsdesign.FlagsDesignRenderAndExportEngine
import com.example.data.flagsdesign.FlagsDesignShapeEngine
import com.example.model.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FlagsDesignTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun all_34_mask_shapes_generate_valid_non_empty_paths() {
        assertEquals(34, FdMaskShape.entries.size)
        val rect = RectF(0f, 0f, 240f, 240f)
        val bounds = RectF()
        FdMaskShape.entries.forEach { shape ->
            val path = FlagsDesignShapeEngine.buildMaskPath(
                shape = shape,
                rect = rect,
                cornerRadius = FdCornerRadiusConfig(uniformDp = 24f),
                densityScale = 1f,
                maskRotationDeg = 15f
            )
            path.computeBounds(bounds, true)
            assertTrue("Shape ${shape.name} should have positive width", bounds.width() > 1f)
            assertTrue("Shape ${shape.name} should have positive height", bounds.height() > 1f)
        }
    }

    @Test
    fun all_14_templates_are_complete_and_editable() {
        val templates = FlagsDesignCatalog.builtInTemplates
        assertEquals(14, templates.size)
        templates.forEach { tpl ->
            assertTrue(tpl.isTemplate)
            assertTrue(tpl.canvas.widthPx >= 200)
            assertTrue(tpl.canvas.heightPx >= 200)
            assertTrue("Template ${tpl.name} should have editable layers", tpl.layers.size >= 4)
        }
    }

    @Test
    fun project_json_round_trip_preserves_all_layer_types_and_settings() {
        val project = FdProject(
            name = "MetaConfig Launch Graphic",
            favorite = true,
            tags = listOf("instagram", "release"),
            canvas = FdCanvasConfig(widthPx = 1080, heightPx = 1350, showGrid = true, enableSnapping = true),
            background = FdBackgroundState(
                type = FdBackgroundType.GRADIENT,
                gradientType = FdGradientType.RADIAL,
                gradientStops = listOf(FdGradientStop(0xFF0A0F14L, 0f), FdGradientStop(0xFF00E676L, 1f)),
                adjustments = FdImageAdjustments(brightness = 0.2f, contrast = 1.15f, effectPreset = FdEffectPreset.VIVID)
            ),
            layers = listOf(
                FdLayer(
                    name = "Masked Overlay",
                    type = FdLayerType.IMAGE_OVERLAY,
                    imageUri = "content://media/external/images/media/42",
                    maskShape = FdMaskShape.HEXAGON,
                    maskRotationDeg = 30f,
                    cornerRadius = FdCornerRadiusConfig(independent = true, topLeftDp = 12f, topRightDp = 24f, bottomRightDp = 36f, bottomLeftDp = 8f),
                    border = FdBorderConfig(enabled = true, style = FdBorderStyle.NEON, glowIntensity = 0.9f, thicknessDp = 4f),
                    crop = FdCropRect(0.1f, 0.1f, 0.9f, 0.9f, FdCropRatio.SQUARE)
                ),
                FdLayer(
                    name = "Title",
                    type = FdLayerType.TEXT,
                    textStyle = FdTextStyle(
                        text = "Line 1\nLine 2",
                        fontId = "bold_sans",
                        fontSizeSp = 36f,
                        gradientEnabled = true,
                        bgEnabled = true,
                        curvedAmount = 0.35f
                    )
                ),
                FdLayer(
                    name = "Ribbon Element",
                    type = FdLayerType.SHAPE_ELEMENT,
                    shapeKind = FdShapeElementKind.RIBBON,
                    shapeColorHex = 0xFFE1306CL
                ),
                FdLayer(
                    name = "Brush Layer",
                    type = FdLayerType.DRAWING,
                    strokes = listOf(
                        FdStroke(
                            brushType = FdBrushType.NEON,
                            colorHex = 0xFF00F5D4L,
                            sizeDp = 10f,
                            points = listOf(FdStrokePoint(0.1f, 0.2f), FdStrokePoint(0.5f, 0.4f), FdStrokePoint(0.8f, 0.6f))
                        )
                    )
                )
            )
        )

        val json = FlagsDesignProjectStore.projectToJson(project)
        val restored = FlagsDesignProjectStore.projectFromJson(json)

        assertEquals(project.name, restored.name)
        assertTrue(restored.favorite)
        assertEquals(FdGradientType.RADIAL, restored.background.gradientType)
        assertEquals(FdEffectPreset.VIVID, restored.background.adjustments.effectPreset)
        assertEquals(4, restored.layers.size)
        assertEquals(FdMaskShape.HEXAGON, restored.layers[0].maskShape)
        assertTrue(restored.layers[0].cornerRadius.independent)
        assertEquals(FdBorderStyle.NEON, restored.layers[0].border.style)
        assertEquals("Line 1\nLine 2", restored.layers[1].textStyle?.text)
        assertEquals(FdShapeElementKind.RIBBON, restored.layers[2].shapeKind)
        assertEquals(3, restored.layers[3].strokes.first().points.size)
    }

    @Test
    fun autosave_recovery_and_project_crud_work() {
        val sample = FlagsDesignCatalog.builtInTemplates.first().copy(id = "p_test_1", isTemplate = false, name = "Alpha Draft")
        FlagsDesignProjectStore.saveRecoverySnapshot(context, sample)
        val rec = FlagsDesignProjectStore.loadRecoverySnapshot(context)
        assertNotNull(rec)
        assertEquals("Alpha Draft", rec?.name)

        FlagsDesignProjectStore.clearRecoverySnapshot(context)
        assertNull(FlagsDesignProjectStore.loadRecoverySnapshot(context))

        val saved = FlagsDesignProjectStore.upsertProject(context, sample)
        assertTrue(saved.any { it.id == "p_test_1" })

        val afterDelete = FlagsDesignProjectStore.deleteProject(context, "p_test_1")
        assertFalse(afterDelete.any { it.id == "p_test_1" })
    }

    @Test
    fun gallery_filter_and_sort_modes_work_accurately() {
        val photos = listOf(
            FdGalleryPhoto(1, "uri://1", "zeta.png", "Screenshots", 100L, 500L, 1080, 1920, "image/png", isScreenshot = true),
            FdGalleryPhoto(2, "uri://2", "alpha.jpg", "Camera", 300L, 2000L, 4000, 3000, "image/jpeg", isCamera = true),
            FdGalleryPhoto(3, "uri://3", "beta.webp", "Downloads", 200L, 1200L, 1920, 1080, "image/webp", isDownload = true)
        )
        assertEquals(1, FlagsDesignGalleryRepository.filterAndSort(photos, FdGalleryFilter.SCREENSHOTS, FdGallerySort.DATE_DESC, "", null, emptySet(), emptyList()).size)
        assertEquals(1, FlagsDesignGalleryRepository.filterAndSort(photos, FdGalleryFilter.FAVORITES, FdGallerySort.DATE_DESC, "", null, setOf("uri://2"), emptyList()).size)
        assertEquals(1, FlagsDesignGalleryRepository.filterAndSort(photos, FdGalleryFilter.RECENTLY_USED, FdGallerySort.DATE_DESC, "", null, emptySet(), listOf("uri://3")).size)
        assertEquals("alpha.jpg", FlagsDesignGalleryRepository.filterAndSort(photos, FdGalleryFilter.ALL, FdGallerySort.NAME_ASC, "", null, emptySet(), emptyList()).first().displayName)
        assertEquals(2L, FlagsDesignGalleryRepository.filterAndSort(photos, FdGalleryFilter.ALL, FdGallerySort.RESOLUTION_DESC, "", null, emptySet(), emptyList()).first().id)
        assertEquals(1L, FlagsDesignGalleryRepository.filterAndSort(photos, FdGalleryFilter.ALL, FdGallerySort.DATE_ASC, "", null, emptySet(), emptyList()).first().id)
        assertEquals(2L, FlagsDesignGalleryRepository.filterAndSort(photos, FdGalleryFilter.ALL, FdGallerySort.SIZE_DESC, "", null, emptySet(), emptyList()).first().id)
        assertEquals(1, FlagsDesignGalleryRepository.filterAndSort(photos, FdGalleryFilter.ALL, FdGallerySort.DATE_DESC, "beta", null, emptySet(), emptyList()).size)
    }

    @Test
    fun render_and_export_engine_produces_valid_png_jpeg_webp_and_pdf_outputs() = runBlocking {
        val project = FlagsDesignCatalog.builtInTemplates.first().copy(
            canvas = FdCanvasConfig(widthPx = 360, heightPx = 450),
            layers = FlagsDesignCatalog.builtInTemplates.first().layers + FdLayer(
                name = "Test Drawing",
                type = FdLayerType.DRAWING,
                strokes = listOf(
                    FdStroke(
                        brushType = FdBrushType.FREEHAND,
                        colorHex = 0xFF00E676L,
                        sizeDp = 6f,
                        points = listOf(FdStrokePoint(0.2f, 0.2f), FdStrokePoint(0.8f, 0.8f))
                    ),
                    FdStroke(
                        brushType = FdBrushType.ERASER,
                        sizeDp = 8f,
                        points = listOf(FdStrokePoint(0.5f, 0.5f), FdStrokePoint(0.55f, 0.55f))
                    )
                )
            )
        )

        val bmp = FlagsDesignRenderAndExportEngine.renderProject(context, project, 360, 450)
        assertEquals(360, bmp.width)
        assertEquals(450, bmp.height)
        bmp.recycle()

        listOf(FdExportFormat.PNG, FdExportFormat.JPEG, FdExportFormat.WEBP, FdExportFormat.PDF).forEach { fmt ->
            val res = FlagsDesignRenderAndExportEngine.exportToBytes(
                context,
                project,
                FdExportConfig(format = fmt, widthPx = 360, heightPx = 450, qualityPreset = FdExportQualityPreset.STANDARD)
            )
            assertTrue("Export failed for ${fmt.name}: ${res.exceptionOrNull()?.message}", res.isSuccess)
            val bytes = res.getOrThrow().first
            assertTrue("Export bytes empty for ${fmt.name}", bytes.isNotEmpty())
        }
    }
}
