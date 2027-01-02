package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.flagsdesign.FlagsDesignCatalog
import com.example.data.flagsdesign.FlagsDesignGalleryRepository
import com.example.data.flagsdesign.FlagsDesignProjectStore
import com.example.data.flagsdesign.FlagsDesignRenderAndExportEngine
import com.example.data.flagsdesign.GalleryPermissionState
import com.example.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.ArrayDeque
import java.util.UUID
import kotlin.math.max

enum class FlagsDesignDestination {
    GALLERY,
    EDITOR,
    PROJECTS_TEMPLATES,
    EXPORT
}

data class FdBrushSettings(
    val brushType: FdBrushType = FdBrushType.FREEHAND,
    val colorHex: Long = 0xFF00E676L,
    val sizeDp: Float = 8f,
    val opacity: Float = 1f,
    val hardness: Float = 0.8f,
    val smoothing: Float = 0.5f,
    val spacing: Float = 0.1f
)

data class FdExportUiState(
    val isExporting: Boolean = false,
    val config: FdExportConfig = FdExportConfig(),
    val lastResult: FlagsDesignRenderAndExportEngine.ExportResult? = null,
    val errorMessage: String? = null,
    val heicSupported: Boolean = FlagsDesignRenderAndExportEngine.isHeicEncodingSupported()
)

data class FlagsDesignUiState(
    val destination: FlagsDesignDestination = FlagsDesignDestination.GALLERY,
    // Gallery
    val permissionState: GalleryPermissionState = GalleryPermissionState.DENIED,
    val isLoadingGallery: Boolean = false,
    val galleryPhotos: List<FdGalleryPhoto> = emptyList(),
    val galleryFilter: FdGalleryFilter = FdGalleryFilter.ALL,
    val gallerySort: FdGallerySort = FdGallerySort.DATE_DESC,
    val galleryQuery: String = "",
    val selectedFolder: String? = null,
    val galleryGridColumns: Int = 2,
    val multiSelectMode: Boolean = false,
    val multiSelectedUris: Set<String> = emptySet(),
    val pickedActionPhoto: FdGalleryPhoto? = null,
    // Prefs & Assets
    val prefs: FlagsDesignProjectStore.EditorPrefs = FlagsDesignProjectStore.EditorPrefs(),
    val projects: List<FdProject> = emptyList(),
    val recoveryProject: FdProject? = null,
    // Active Editor
    val activeProject: FdProject = FdProject(),
    val selectedLayerId: String? = null,
    val multiSelectedLayerIds: Set<String> = emptySet(),
    val activeTool: FdEditorTool = FdEditorTool.BACKGROUND,
    val toolPanelExpanded: Boolean = true,
    val beforeAfterMode: Boolean = false,
    val fullScreenPreview: Boolean = false,
    val eyedropperMode: Boolean = false,
    val brushSettings: FdBrushSettings = FdBrushSettings(),
    val clipboardLayer: FdLayer? = null,
    val copiedStyleLayer: FdLayer? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isRenderingPreview: Boolean = false,
    val previewBitmap: Bitmap? = null,
    val statusToast: String? = null,
    // Export
    val exportState: FdExportUiState = FdExportUiState()
) {
    val selectedLayer: FdLayer?
        get() = activeProject.layers.firstOrNull { it.id == selectedLayerId }

    val allFonts: List<FdFontDescriptor>
        get() = prefs.customFonts + FlagsDesignCatalog.builtInFonts

    val availableFolders: List<String>
        get() = galleryPhotos.map { it.folderName }.distinct().sorted()

    val filteredGalleryPhotos: List<FdGalleryPhoto>
        get() = FlagsDesignGalleryRepository.filterAndSort(
            photos = galleryPhotos,
            filter = galleryFilter,
            sort = gallerySort,
            query = galleryQuery,
            selectedFolder = selectedFolder,
            favoriteUris = prefs.favoritePhotoUris,
            recentUris = prefs.recentlyUsedPhotoUris
        )
}

class FlagsDesignViewModel(application: Application) : AndroidViewModel(application) {

    private val appCtx = application.applicationContext
    private val _uiState = MutableStateFlow(FlagsDesignUiState())
    val uiState: StateFlow<FlagsDesignUiState> = _uiState.asStateFlow()

    private val undoStack = ArrayDeque<FdProject>(42)
    private val redoStack = ArrayDeque<FdProject>(42)
    private var autosaveJob: Job? = null
    private var renderJob: Job? = null

    init {
        refreshStoreAndPermissions()
    }

    fun refreshStoreAndPermissions() {
        val perm = FlagsDesignGalleryRepository.checkPermissionState(appCtx)
        val prefs = FlagsDesignProjectStore.loadPrefs(appCtx)
        val projects = FlagsDesignProjectStore.loadProjects(appCtx)
        val recovery = FlagsDesignProjectStore.loadRecoverySnapshot(appCtx)
        _uiState.update {
            it.copy(
                permissionState = perm,
                prefs = prefs,
                projects = projects,
                recoveryProject = recovery
            )
        }
        if (perm != GalleryPermissionState.DENIED) {
            scanGallery()
        }
    }

    fun onPermissionsResult() {
        val perm = FlagsDesignGalleryRepository.checkPermissionState(appCtx)
        _uiState.update { it.copy(permissionState = perm) }
        if (perm != GalleryPermissionState.DENIED) scanGallery()
    }

    fun scanGallery() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingGallery = true) }
            val photos = FlagsDesignGalleryRepository.queryPhotos(appCtx)
            _uiState.update {
                it.copy(
                    isLoadingGallery = false,
                    galleryPhotos = photos,
                    permissionState = FlagsDesignGalleryRepository.checkPermissionState(appCtx)
                )
            }
        }
    }

    fun consumeToast() {
        _uiState.update { it.copy(statusToast = null) }
    }

    private fun toast(msg: String) {
        _uiState.update { it.copy(statusToast = msg) }
    }

    // --- Navigation ---

    fun navigateTo(dest: FlagsDesignDestination) {
        _uiState.update {
            it.copy(
                destination = dest,
                fullScreenPreview = false,
                eyedropperMode = false,
                pickedActionPhoto = null,
                exportState = if (dest == FlagsDesignDestination.EXPORT) {
                    it.exportState.copy(
                        errorMessage = null,
                        lastResult = null,
                        config = it.exportState.config.copy(
                            widthPx = it.activeProject.canvas.widthPx,
                            heightPx = it.activeProject.canvas.heightPx,
                            preserveTransparency = it.activeProject.canvas.transparentBackground,
                            fileName = it.activeProject.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "flags_design" }
                        )
                    )
                } else it.exportState
            )
        }
        if (dest == FlagsDesignDestination.EDITOR) scheduleRender()
    }

    // --- Gallery Controls ---

    fun setGalleryFilter(filter: FdGalleryFilter) {
        _uiState.update {
            it.copy(
                galleryFilter = filter,
                selectedFolder = if (filter == FdGalleryFilter.ALBUMS || filter == FdGalleryFilter.FOLDERS) it.selectedFolder else null
            )
        }
    }

    fun selectFolder(folder: String?) {
        _uiState.update { it.copy(selectedFolder = folder) }
    }

    fun setGallerySort(sort: FdGallerySort) {
        _uiState.update { it.copy(gallerySort = sort) }
    }

    fun setGalleryQuery(query: String) {
        _uiState.update { it.copy(galleryQuery = query) }
    }

    fun setGalleryGridColumns(cols: Int) {
        _uiState.update { it.copy(galleryGridColumns = cols.coerceIn(2, 4)) }
    }

    fun togglePhotoFavorite(uri: String) {
        val prefs = _uiState.value.prefs
        val nextFavs = if (uri in prefs.favoritePhotoUris) prefs.favoritePhotoUris - uri else prefs.favoritePhotoUris + uri
        val next = prefs.copy(favoritePhotoUris = nextFavs)
        FlagsDesignProjectStore.savePrefs(appCtx, next)
        _uiState.update { it.copy(prefs = next) }
    }

    private fun markPhotoUsed(uri: String) {
        val prefs = _uiState.value.prefs
        val nextRecents = (listOf(uri) + prefs.recentlyUsedPhotoUris.filterNot { it == uri }).take(40)
        val next = prefs.copy(recentlyUsedPhotoUris = nextRecents)
        FlagsDesignProjectStore.savePrefs(appCtx, next)
        _uiState.update { it.copy(prefs = next) }
    }

    fun toggleMultiSelectMode(enable: Boolean? = null) {
        _uiState.update {
            val next = enable ?: !it.multiSelectMode
            it.copy(multiSelectMode = next, multiSelectedUris = if (next) it.multiSelectedUris else emptySet())
        }
    }

    fun toggleMultiSelectPhoto(uri: String) {
        _uiState.update {
            val next = if (uri in it.multiSelectedUris) it.multiSelectedUris - uri else it.multiSelectedUris + uri
            it.copy(multiSelectedUris = next, multiSelectMode = next.isNotEmpty() || it.multiSelectMode)
        }
    }

    fun selectAllFilteredPhotos() {
        _uiState.update {
            it.copy(multiSelectMode = true, multiSelectedUris = it.filteredGalleryPhotos.map { p -> p.uri }.toSet())
        }
    }

    fun clearMultiSelection() {
        _uiState.update { it.copy(multiSelectedUris = emptySet(), multiSelectMode = false) }
    }

    fun openPhotoActions(photo: FdGalleryPhoto?) {
        _uiState.update { it.copy(pickedActionPhoto = photo) }
    }

    fun buildSyntheticPhotoForUri(uri: Uri): FdGalleryPhoto {
        val (w, h) = readImageDimensions(uri)
        val name = uri.lastPathSegment?.substringAfterLast('/') ?: "Selected Image"
        return FdGalleryPhoto(
            id = System.currentTimeMillis(),
            uri = uri.toString(),
            displayName = name,
            folderName = "Picked",
            dateAddedSec = System.currentTimeMillis() / 1000L,
            sizeBytes = 0L,
            width = w,
            height = h,
            mimeType = appCtx.contentResolver.getType(uri) ?: "image/*"
        )
    }

    private fun readImageDimensions(uri: Uri): Pair<Int, Int> {
        return runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            appCtx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            opts.outWidth.coerceAtLeast(1) to opts.outHeight.coerceAtLeast(1)
        }.getOrDefault(1080 to 1080)
    }

    private fun getAspectRatioForUri(uriString: String): Float {
        val known = _uiState.value.galleryPhotos.firstOrNull { it.uri == uriString }
        if (known != null && known.width > 0 && known.height > 0) {
            return (known.width.toFloat() / known.height.toFloat()).coerceIn(0.25f, 4f)
        }
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return 1f
        val (w, h) = readImageDimensions(uri)
        return (w.toFloat() / h.toFloat()).coerceIn(0.25f, 4f)
    }

    // --- Opening Images into Editor ---

    fun startBlankProject(preset: CanvasAspectPreset = CanvasAspectPreset.PORTRAIT_4_5) {
        clearHistory()
        val p = FdProject(
            name = "Flag Design ${(_uiState.value.projects.size + 1)}",
            canvas = FdCanvasConfig(widthPx = preset.widthPx, heightPx = preset.heightPx, presetId = preset.id)
        )
        _uiState.update {
            it.copy(
                activeProject = p,
                selectedLayerId = null,
                multiSelectedLayerIds = emptySet(),
                activeTool = FdEditorTool.BACKGROUND,
                toolPanelExpanded = true,
                destination = FlagsDesignDestination.EDITOR
            )
        }
        scheduleAutosaveAndRender()
    }

    fun openPhotoAsNewBackground(uri: String, openCrop: Boolean = false) {
        clearHistory()
        markPhotoUsed(uri)
        val p = FdProject(
            name = "Design ${(_uiState.value.projects.size + 1)}",
            background = FdBackgroundState(type = FdBackgroundType.GALLERY, imageUri = uri, fitMode = FdFitMode.FILL)
        )
        _uiState.update {
            it.copy(
                activeProject = p,
                selectedLayerId = null,
                pickedActionPhoto = null,
                activeTool = if (openCrop) FdEditorTool.CROP else FdEditorTool.BACKGROUND,
                toolPanelExpanded = true,
                destination = FlagsDesignDestination.EDITOR
            )
        }
        scheduleAutosaveAndRender()
    }

    fun setAsCurrentBackground(uri: String) {
        markPhotoUsed(uri)
        commitEdit("Set Background") { p ->
            p.copy(
                canvas = p.canvas.copy(transparentBackground = false),
                background = p.background.copy(
                    type = FdBackgroundType.GALLERY,
                    imageUri = uri,
                    crop = FdCropRect(),
                    zoom = 1f,
                    panX = 0f,
                    panY = 0f
                )
            )
        }
        _uiState.update {
            it.copy(
                pickedActionPhoto = null,
                selectedLayerId = null,
                activeTool = FdEditorTool.BACKGROUND,
                destination = FlagsDesignDestination.EDITOR
            )
        }
        toast("Background updated")
    }

    fun addPhotoAsOverlay(uri: String, openCrop: Boolean = false) {
        markPhotoUsed(uri)
        val aspect = getAspectRatioForUri(uri)
        val widthRatio = 0.56f
        val heightRatio = (widthRatio / aspect).coerceIn(0.18f, 0.85f)
        val count = _uiState.value.activeProject.layers.count { it.type == FdLayerType.IMAGE_OVERLAY } + 1
        val jitter = ((count - 1) % 4) * 0.03f
        val layer = FdLayer(
            name = "Image $count",
            type = FdLayerType.IMAGE_OVERLAY,
            x = (0.5f + jitter).coerceIn(0.2f, 0.8f),
            y = (0.5f + jitter).coerceIn(0.2f, 0.8f),
            widthRatio = widthRatio,
            heightRatio = heightRatio,
            imageUri = uri,
            imageIntrinsicAspect = aspect,
            cornerRadius = FdCornerRadiusConfig(uniformDp = 16f),
            maskShape = FdMaskShape.ROUNDED_RECT
        )
        commitEdit("Add Overlay") { p -> p.copy(layers = p.layers + layer) }
        _uiState.update {
            it.copy(
                selectedLayerId = layer.id,
                pickedActionPhoto = null,
                activeTool = if (openCrop) FdEditorTool.CROP else FdEditorTool.OVERLAY,
                toolPanelExpanded = true,
                destination = FlagsDesignDestination.EDITOR
            )
        }
        toast("Overlay added")
    }

    fun addMultiSelectedAsOverlays() {
        val uris = _uiState.value.multiSelectedUris.toList()
        if (uris.isEmpty()) return
        val baseCount = _uiState.value.activeProject.layers.count { it.type == FdLayerType.IMAGE_OVERLAY }
        val newLayers = uris.mapIndexed { idx, uri ->
            markPhotoUsed(uri)
            val aspect = getAspectRatioForUri(uri)
            val wr = 0.44f
            val hr = (wr / aspect).coerceIn(0.16f, 0.72f)
            FdLayer(
                name = "Image ${baseCount + idx + 1}",
                type = FdLayerType.IMAGE_OVERLAY,
                x = (0.32f + (idx % 2) * 0.36f).coerceIn(0.18f, 0.82f),
                y = (0.34f + ((idx / 2) % 3) * 0.24f).coerceIn(0.18f, 0.82f),
                widthRatio = wr,
                heightRatio = hr,
                imageUri = uri,
                imageIntrinsicAspect = aspect,
                cornerRadius = FdCornerRadiusConfig(uniformDp = 14f)
            )
        }
        commitEdit("Add Overlays") { p -> p.copy(layers = p.layers + newLayers) }
        _uiState.update {
            it.copy(
                multiSelectedUris = emptySet(),
                multiSelectMode = false,
                selectedLayerId = newLayers.last().id,
                activeTool = FdEditorTool.LAYERS,
                destination = FlagsDesignDestination.EDITOR
            )
        }
        toast("Added ${newLayers.size} overlays")
    }

    fun replaceSelectedLayerImage(uri: String) {
        val sel = _uiState.value.selectedLayer
        if (sel == null || sel.type != FdLayerType.IMAGE_OVERLAY) {
            addPhotoAsOverlay(uri)
            return
        }
        markPhotoUsed(uri)
        val aspect = getAspectRatioForUri(uri)
        updateSelectedLayer {
            it.copy(
                imageUri = uri,
                imageIntrinsicAspect = aspect,
                crop = FdCropRect(),
                heightRatio = (it.widthRatio / aspect).coerceIn(0.15f, 1.2f)
            )
        }
        _uiState.update { it.copy(pickedActionPhoto = null, destination = FlagsDesignDestination.EDITOR) }
        toast("Layer image replaced")
    }

    // --- Undo / Redo / History ---

    private fun clearHistory() {
        undoStack.clear()
        redoStack.clear()
        _uiState.update { it.copy(canUndo = false, canRedo = false) }
    }

    private fun commitEdit(recordUndo: Boolean = true, transform: (FdProject) -> FdProject) {
        val current = _uiState.value.activeProject
        val next = transform(current).copy(updatedAtMs = System.currentTimeMillis())
        if (next == current) return
        if (recordUndo) {
            undoStack.addLast(current)
            while (undoStack.size > 40) undoStack.removeFirst()
            redoStack.clear()
        }
        _uiState.update {
            it.copy(
                activeProject = next,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        scheduleAutosaveAndRender()
    }

    fun commitEdit(@Suppress("UNUSED_PARAMETER") label: String, transform: (FdProject) -> FdProject) {
        commitEdit(recordUndo = true, transform = transform)
    }

    fun pushUndoSnapshot() {
        val current = _uiState.value.activeProject
        undoStack.addLast(current)
        while (undoStack.size > 40) undoStack.removeFirst()
        redoStack.clear()
        _uiState.update { it.copy(canUndo = undoStack.isNotEmpty(), canRedo = false) }
    }

    fun undo() {
        val prev = undoStack.pollLast() ?: return
        redoStack.addLast(_uiState.value.activeProject)
        _uiState.update {
            val validSel = it.selectedLayerId?.takeIf { id -> prev.layers.any { l -> l.id == id } }
            it.copy(
                activeProject = prev,
                selectedLayerId = validSel,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        scheduleAutosaveAndRender()
    }

    fun redo() {
        val next = redoStack.pollLast() ?: return
        undoStack.addLast(_uiState.value.activeProject)
        _uiState.update {
            val validSel = it.selectedLayerId?.takeIf { id -> next.layers.any { l -> l.id == id } }
            it.copy(
                activeProject = next,
                selectedLayerId = validSel,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        scheduleAutosaveAndRender()
    }

    // --- Tool & Canvas Modes ---

    fun selectEditorTool(tool: FdEditorTool) {
        _uiState.update {
            val toggleExpand = if (it.activeTool == tool) !it.toolPanelExpanded else true
            it.copy(activeTool = tool, toolPanelExpanded = toggleExpand, eyedropperMode = false)
        }
        if (tool == FdEditorTool.BRUSH) ensureDrawingLayerExists()
    }

    fun setToolPanelExpanded(expanded: Boolean) {
        _uiState.update { it.copy(toolPanelExpanded = expanded) }
    }

    fun toggleFullScreenPreview(force: Boolean? = null) {
        _uiState.update { it.copy(fullScreenPreview = force ?: !it.fullScreenPreview, eyedropperMode = false) }
    }

    fun toggleBeforeAfterMode() {
        _uiState.update { it.copy(beforeAfterMode = !it.beforeAfterMode) }
        scheduleRender()
    }

    fun toggleEyedropperMode(enable: Boolean? = null) {
        _uiState.update { it.copy(eyedropperMode = enable ?: !it.eyedropperMode) }
    }

    fun pickColorFromCanvasNormalized(nx: Float, ny: Float): Long? {
        val bmp = _uiState.value.previewBitmap ?: return null
        val px = (nx.coerceIn(0f, 1f) * (bmp.width - 1)).toInt()
        val py = (ny.coerceIn(0f, 1f) * (bmp.height - 1)).toInt()
        val argb = bmp.getPixel(px, py).toLong() and 0xFFFFFFFFL
        recordRecentColor(argb)
        _uiState.update { it.copy(eyedropperMode = false) }
        toast(String.format("Picked #%06X", argb and 0xFFFFFFL))
        return argb
    }

    fun recordRecentColor(colorHex: Long) {
        val prefs = _uiState.value.prefs
        val next = prefs.copy(recentColors = (listOf(colorHex) + prefs.recentColors.filterNot { it == colorHex }).take(18))
        FlagsDesignProjectStore.savePrefs(appCtx, next)
        _uiState.update { it.copy(prefs = next) }
    }

    fun toggleSaveColor(colorHex: Long) {
        val prefs = _uiState.value.prefs
        val saved = if (colorHex in prefs.savedColors) prefs.savedColors - colorHex else (listOf(colorHex) + prefs.savedColors).take(36)
        val next = prefs.copy(savedColors = saved)
        FlagsDesignProjectStore.savePrefs(appCtx, next)
        _uiState.update { it.copy(prefs = next) }
    }

    // --- Canvas & Background Editing ---

    fun updateCanvas(recordUndo: Boolean = true, transform: (FdCanvasConfig) -> FdCanvasConfig) {
        commitEdit(recordUndo) { it.copy(canvas = transform(it.canvas)) }
    }

    fun resizeCanvas(widthPx: Int, heightPx: Int, presetId: String, mode: CanvasResizeMode) {
        val safeW = widthPx.coerceIn(200, 4096)
        val safeH = heightPx.coerceIn(200, 4096)
        commitEdit("Resize Canvas") { p ->
            val oldAspect = p.canvas.aspectRatio
            val newAspect = safeW.toFloat() / safeH.toFloat()
            val layers = when (mode) {
                CanvasResizeMode.PRESERVE_POSITIONS -> p.layers
                CanvasResizeMode.FIT -> {
                    val scale = (oldAspect / newAspect).coerceIn(0.6f, 1.0f)
                    p.layers.map { l ->
                        if (l.type == FdLayerType.DRAWING) l else l.copy(widthRatio = (l.widthRatio * scale).coerceIn(0.08f, 2f), heightRatio = (l.heightRatio * scale).coerceIn(0.04f, 2f))
                    }
                }
                CanvasResizeMode.FILL -> {
                    val scale = (newAspect / oldAspect).coerceIn(0.85f, 1.25f)
                    p.layers.map { l ->
                        if (l.type == FdLayerType.DRAWING) l else l.copy(widthRatio = (l.widthRatio * scale).coerceIn(0.08f, 2f), heightRatio = (l.heightRatio * scale).coerceIn(0.04f, 2f))
                    }
                }
            }
            p.copy(canvas = p.canvas.copy(widthPx = safeW, heightPx = safeH, presetId = presetId), layers = layers)
        }
    }

    fun updateBackground(recordUndo: Boolean = false, transform: (FdBackgroundState) -> FdBackgroundState) {
        commitEdit(recordUndo) { it.copy(background = transform(it.background), canvas = it.canvas.copy(transparentBackground = false)) }
    }

    fun applyBuiltInBackground(bg: FdBuiltInBackground) {
        commitEdit("Apply Background") { p ->
            p.copy(
                canvas = p.canvas.copy(transparentBackground = false),
                background = p.background.copy(
                    type = bg.type,
                    solidColorHex = bg.solidHex,
                    gradientType = bg.gradientType,
                    gradientAngleDeg = bg.angleDeg,
                    gradientStops = bg.stops.ifEmpty { p.background.gradientStops },
                    builtInPatternId = bg.patternId
                )
            )
        }
    }

    fun resetBackground() {
        commitEdit("Reset Background") { p ->
            p.copy(background = p.background.copy(crop = FdCropRect(), zoom = 1f, panX = 0f, panY = 0f, rotationDeg = 0f, flipH = false, flipV = false, opacity = 1f, adjustments = FdImageAdjustments()))
        }
    }

    // --- Layer Selection & Manipulation ---

    fun selectLayer(layerId: String?) {
        _uiState.update { it.copy(selectedLayerId = layerId, multiSelectedLayerIds = emptySet()) }
    }

    fun toggleLayerMultiSelect(layerId: String) {
        _uiState.update {
            val next = if (layerId in it.multiSelectedLayerIds) it.multiSelectedLayerIds - layerId else it.multiSelectedLayerIds + layerId
            it.copy(multiSelectedLayerIds = next)
        }
    }

    fun hitTestLayerAt(nx: Float, ny: Float): FdLayer? {
        val p = _uiState.value.activeProject
        val aspect = p.canvas.aspectRatio
        return p.layers.asReversed().firstOrNull { l ->
            if (!l.visible || l.locked || l.type == FdLayerType.DRAWING) return@firstOrNull false
            val halfW = (l.widthRatio * 0.55f).coerceAtLeast(0.08f)
            val halfH = ((l.heightRatio * aspect) * 0.55f).coerceAtLeast(0.08f)
            nx in (l.x - halfW)..(l.x + halfW) && ny in (l.y - halfH)..(l.y + halfH)
        }
    }

    fun transformSelectedLayerLive(dxNorm: Float, dyNorm: Float, zoomFactor: Float, rotateDeltaDeg: Float) {
        val sel = _uiState.value.selectedLayer ?: return
        if (sel.locked) return
        val snap = _uiState.value.activeProject.canvas.enableSnapping
        var nx = (sel.x + dxNorm).coerceIn(0f, 1f)
        var ny = (sel.y + dyNorm).coerceIn(0f, 1f)
        if (snap) {
            if (kotlin.math.abs(nx - 0.5f) < 0.018f) nx = 0.5f
            if (kotlin.math.abs(ny - 0.5f) < 0.018f) ny = 0.5f
        }
        val nextW = (sel.widthRatio * zoomFactor).coerceIn(0.06f, 2.5f)
        val nextH = (sel.heightRatio * zoomFactor).coerceIn(0.03f, 2.5f)
        val nextRot = ((sel.rotationDeg + rotateDeltaDeg) % 360f)

        val groupId = sel.groupId
        commitEdit(recordUndo = false) { p ->
            p.copy(
                layers = p.layers.map { l ->
                    when {
                        l.id == sel.id -> l.copy(x = nx, y = ny, widthRatio = nextW, heightRatio = nextH, rotationDeg = nextRot)
                        groupId != null && l.groupId == groupId && !l.locked -> l.copy(x = (l.x + dxNorm).coerceIn(0f, 1f), y = (l.y + dyNorm).coerceIn(0f, 1f))
                        else -> l
                    }
                }
            )
        }
    }

    fun updateSelectedLayer(recordUndo: Boolean = false, transform: (FdLayer) -> FdLayer) {
        val id = _uiState.value.selectedLayerId ?: return
        commitEdit(recordUndo) { p ->
            p.copy(layers = p.layers.map { if (it.id == id) transform(it) else it })
        }
    }

    fun updateLayerById(id: String, recordUndo: Boolean = true, transform: (FdLayer) -> FdLayer) {
        commitEdit(recordUndo) { p ->
            p.copy(layers = p.layers.map { if (it.id == id) transform(it) else it })
        }
    }

    fun duplicateLayer(id: String? = _uiState.value.selectedLayerId) {
        val src = _uiState.value.activeProject.layers.firstOrNull { it.id == id } ?: return
        val copy = src.copy(
            id = UUID.randomUUID().toString(),
            name = "${src.name} Copy",
            x = (src.x + 0.04f).coerceAtMost(0.92f),
            y = (src.y + 0.04f).coerceAtMost(0.92f)
        )
        commitEdit("Duplicate Layer") { p -> p.copy(layers = p.layers + copy) }
        selectLayer(copy.id)
    }

    fun deleteLayer(id: String? = _uiState.value.selectedLayerId) {
        if (id == null) return
        commitEdit("Delete Layer") { p -> p.copy(layers = p.layers.filterNot { it.id == id }) }
        _uiState.update { it.copy(selectedLayerId = if (it.selectedLayerId == id) null else it.selectedLayerId) }
    }

    fun reorderLayer(id: String, moveUp: Boolean) {
        commitEdit("Reorder Layer") { p ->
            val list = p.layers.toMutableList()
            val idx = list.indexOfFirst { it.id == id }
            if (idx < 0) return@commitEdit p
            val target = if (moveUp) idx + 1 else idx - 1
            if (target in list.indices) {
                val item = list.removeAt(idx)
                list.add(target, item)
            }
            p.copy(layers = list)
        }
    }

    fun bringToFront(id: String) {
        commitEdit("Bring to Front") { p ->
            val target = p.layers.firstOrNull { it.id == id } ?: return@commitEdit p
            p.copy(layers = p.layers.filterNot { it.id == id } + target)
        }
    }

    fun sendToBack(id: String) {
        commitEdit("Send to Back") { p ->
            val target = p.layers.firstOrNull { it.id == id } ?: return@commitEdit p
            p.copy(layers = listOf(target) + p.layers.filterNot { it.id == id })
        }
    }

    fun copyLayer(id: String? = _uiState.value.selectedLayerId) {
        val src = _uiState.value.activeProject.layers.firstOrNull { it.id == id } ?: return
        _uiState.update { it.copy(clipboardLayer = src) }
        toast("Layer copied")
    }

    fun pasteLayer() {
        val src = _uiState.value.clipboardLayer ?: return
        val pasted = src.copy(
            id = UUID.randomUUID().toString(),
            name = "${src.name} Paste",
            x = (src.x + 0.05f).coerceAtMost(0.92f),
            y = (src.y + 0.05f).coerceAtMost(0.92f)
        )
        commitEdit("Paste Layer") { p -> p.copy(layers = p.layers + pasted) }
        selectLayer(pasted.id)
    }

    fun copyLayerStyle(id: String? = _uiState.value.selectedLayerId) {
        val src = _uiState.value.activeProject.layers.firstOrNull { it.id == id } ?: return
        _uiState.update { it.copy(copiedStyleLayer = src) }
        toast("Style copied")
    }

    fun pasteLayerStyle(id: String? = _uiState.value.selectedLayerId) {
        val styleSrc = _uiState.value.copiedStyleLayer ?: return
        if (id == null) return
        updateLayerById(id) { target ->
            target.copy(
                opacity = styleSrc.opacity,
                cornerRadius = styleSrc.cornerRadius,
                border = styleSrc.border,
                maskShape = styleSrc.maskShape,
                adjustments = styleSrc.adjustments,
                textStyle = if (target.textStyle != null && styleSrc.textStyle != null) {
                    styleSrc.textStyle.copy(text = target.textStyle.text)
                } else target.textStyle
            )
        }
        toast("Style applied")
    }

    fun groupSelectedLayers() {
        val ids = _uiState.value.multiSelectedLayerIds
        if (ids.size < 2) return
        val gid = "grp_${UUID.randomUUID().toString().take(8)}"
        commitEdit("Group Layers") { p ->
            p.copy(layers = p.layers.map { if (it.id in ids) it.copy(groupId = gid) else it })
        }
        toast("Grouped ${ids.size} layers")
    }

    fun ungroupSelectedLayer(id: String? = _uiState.value.selectedLayerId) {
        val gid = _uiState.value.activeProject.layers.firstOrNull { it.id == id }?.groupId ?: return
        commitEdit("Ungroup Layers") { p ->
            p.copy(layers = p.layers.map { if (it.groupId == gid) it.copy(groupId = null) else it })
        }
        toast("Ungrouped")
    }

    fun mergeSelectedDrawingLayers() {
        val ids = _uiState.value.multiSelectedLayerIds
        val drawingLayers = _uiState.value.activeProject.layers.filter { it.id in ids && it.type == FdLayerType.DRAWING }
        if (drawingLayers.size < 2) {
            toast("Select 2+ drawing layers to merge")
            return
        }
        val merged = drawingLayers.first().copy(
            name = "Merged Drawing",
            strokes = drawingLayers.flatMap { it.strokes }
        )
        val dropIds = drawingLayers.drop(1).map { it.id }.toSet()
        commitEdit("Merge Drawings") { p ->
            p.copy(layers = p.layers.mapNotNull {
                when {
                    it.id == merged.id -> merged
                    it.id in dropIds -> null
                    else -> it
                }
            })
        }
        _uiState.update { it.copy(multiSelectedLayerIds = emptySet(), selectedLayerId = merged.id) }
        toast("Merged drawing layers")
    }

    fun resetSelectedLayerTransform() {
        updateSelectedLayer(recordUndo = true) {
            it.copy(rotationDeg = 0f, flipH = false, flipV = false, opacity = 1f, x = 0.5f, y = 0.5f)
        }
    }

    // --- Text, Elements & Brush ---

    fun addTextLayer(preset: FdTextStyle = FdTextStyle()) {
        val count = _uiState.value.activeProject.layers.count { it.type == FdLayerType.TEXT } + 1
        val layer = FdLayer(
            name = "Text $count",
            type = FdLayerType.TEXT,
            x = 0.5f,
            y = (0.42f + ((count - 1) % 4) * 0.08f).coerceAtMost(0.84f),
            widthRatio = 0.78f,
            heightRatio = 0.16f,
            textStyle = preset
        )
        commitEdit("Add Text") { p -> p.copy(layers = p.layers + layer) }
        _uiState.update { it.copy(selectedLayerId = layer.id, activeTool = FdEditorTool.TEXT, toolPanelExpanded = true) }
    }

    fun recordRecentFont(fontId: String) {
        val prefs = _uiState.value.prefs
        val next = prefs.copy(recentFontIds = (listOf(fontId) + prefs.recentFontIds.filterNot { it == fontId }).take(16))
        FlagsDesignProjectStore.savePrefs(appCtx, next)
        _uiState.update { it.copy(prefs = next) }
    }

    fun toggleFavoriteFont(fontId: String) {
        val prefs = _uiState.value.prefs
        val nextFavs = if (fontId in prefs.favoriteFontIds) prefs.favoriteFontIds - fontId else prefs.favoriteFontIds + fontId
        val next = prefs.copy(favoriteFontIds = nextFavs)
        FlagsDesignProjectStore.savePrefs(appCtx, next)
        _uiState.update { it.copy(prefs = next) }
    }

    fun importCustomFont(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = FlagsDesignProjectStore.importCustomFont(appCtx, uri)
            withContext(Dispatchers.Main) {
                res.onSuccess { desc ->
                    val updatedPrefs = FlagsDesignProjectStore.loadPrefs(appCtx)
                    _uiState.update { it.copy(prefs = updatedPrefs) }
                    updateSelectedLayer(recordUndo = true) { l ->
                        l.copy(textStyle = l.textStyle?.copy(fontId = desc.id))
                    }
                    toast("Imported font: ${desc.displayName}")
                }.onFailure { err ->
                    toast(err.message ?: "Failed to import font")
                }
            }
        }
    }

    fun addShapeElement(kind: FdShapeElementKind, colorHex: Long = 0xFF00E676L) {
        val count = _uiState.value.activeProject.layers.count { it.type == FdLayerType.SHAPE_ELEMENT } + 1
        val isLine = kind == FdShapeElementKind.LINE || kind == FdShapeElementKind.DIVIDER
        val layer = FdLayer(
            name = "${kind.label} $count",
            type = FdLayerType.SHAPE_ELEMENT,
            x = 0.5f,
            y = 0.5f,
            widthRatio = if (isLine) 0.65f else 0.34f,
            heightRatio = when {
                isLine -> 0.015f
                kind == FdShapeElementKind.BADGE || kind == FdShapeElementKind.LABEL || kind == FdShapeElementKind.BANNER -> 0.10f
                else -> 0.28f
            },
            shapeKind = kind,
            shapeColorHex = colorHex,
            cornerRadius = FdCornerRadiusConfig(uniformDp = 12f)
        )
        commitEdit("Add Element") { p -> p.copy(layers = p.layers + layer) }
        _uiState.update { it.copy(selectedLayerId = layer.id) }
    }

    fun updateBrushSettings(transform: (FdBrushSettings) -> FdBrushSettings) {
        _uiState.update { it.copy(brushSettings = transform(it.brushSettings)) }
    }

    private fun ensureDrawingLayerExists(): FdLayer {
        val existing = _uiState.value.activeProject.layers.lastOrNull { it.type == FdLayerType.DRAWING && !it.locked }
        if (existing != null) {
            _uiState.update { it.copy(selectedLayerId = existing.id) }
            return existing
        }
        val created = FdLayer(name = "Drawing Layer", type = FdLayerType.DRAWING, x = 0.5f, y = 0.5f, widthRatio = 1f, heightRatio = 1f)
        commitEdit("Add Drawing Layer") { p -> p.copy(layers = p.layers + created) }
        _uiState.update { it.copy(selectedLayerId = created.id) }
        return created
    }

    fun appendBrushStroke(points: List<FdStrokePoint>) {
        if (points.isEmpty()) return
        val layer = ensureDrawingLayerExists()
        val bs = _uiState.value.brushSettings
        val stroke = FdStroke(
            brushType = bs.brushType,
            colorHex = bs.colorHex,
            sizeDp = bs.sizeDp,
            opacity = bs.opacity,
            hardness = bs.hardness,
            smoothing = bs.smoothing,
            spacing = bs.spacing,
            points = points
        )
        commitEdit("Brush Stroke") { p ->
            p.copy(layers = p.layers.map { if (it.id == layer.id) it.copy(strokes = it.strokes + stroke) else it })
        }
    }

    fun undoLastStroke() {
        val layer = _uiState.value.activeProject.layers.lastOrNull { it.type == FdLayerType.DRAWING } ?: return
        if (layer.strokes.isEmpty()) return
        commitEdit("Undo Stroke") { p ->
            p.copy(layers = p.layers.map { if (it.id == layer.id) it.copy(strokes = it.strokes.dropLast(1)) else it })
        }
    }

    fun clearDrawingLayer() {
        val layer = _uiState.value.activeProject.layers.lastOrNull { it.type == FdLayerType.DRAWING } ?: return
        commitEdit("Clear Drawing") { p ->
            p.copy(layers = p.layers.map { if (it.id == layer.id) it.copy(strokes = emptyList()) else it })
        }
    }

    // --- Projects, Templates & Recovery ---

    fun saveCurrentProject(asNewName: String? = null) {
        val current = _uiState.value.activeProject
        val toSave = if (asNewName != null) {
            current.copy(id = UUID.randomUUID().toString(), name = asNewName.trim().ifBlank { current.name }, isTemplate = false)
        } else {
            current.copy(isTemplate = false)
        }
        val list = FlagsDesignProjectStore.upsertProject(appCtx, toSave)
        FlagsDesignProjectStore.clearRecoverySnapshot(appCtx)
        _uiState.update { it.copy(activeProject = toSave, projects = list, recoveryProject = null) }
        toast("Saved \"${toSave.name}\"")
    }

    fun saveCurrentAsTemplate(name: String) {
        val tpl = _uiState.value.activeProject.copy(
            id = "tpl_custom_${UUID.randomUUID().toString().take(8)}",
            name = name.trim().ifBlank { "Custom Template" },
            isTemplate = true,
            templateCategory = "Custom"
        )
        val list = FlagsDesignProjectStore.upsertProject(appCtx, tpl)
        _uiState.update { it.copy(projects = list) }
        toast("Saved as template")
    }

    fun openProject(project: FdProject, fromTemplate: Boolean = false) {
        clearHistory()
        val opened = if (fromTemplate) {
            project.copy(
                id = UUID.randomUUID().toString(),
                name = "${project.name} Copy",
                isTemplate = false,
                createdAtMs = System.currentTimeMillis(),
                updatedAtMs = System.currentTimeMillis()
            )
        } else project
        _uiState.update {
            it.copy(
                activeProject = opened,
                selectedLayerId = opened.layers.lastOrNull()?.id,
                destination = FlagsDesignDestination.EDITOR,
                toolPanelExpanded = false
            )
        }
        scheduleAutosaveAndRender()
    }

    fun recoverAutosave() {
        val rec = _uiState.value.recoveryProject ?: return
        openProject(rec, fromTemplate = false)
        _uiState.update { it.copy(recoveryProject = null) }
        toast("Recovered unfinished design")
    }

    fun dismissRecovery() {
        FlagsDesignProjectStore.clearRecoverySnapshot(appCtx)
        _uiState.update { it.copy(recoveryProject = null) }
    }

    fun deleteProject(projectId: String) {
        val list = FlagsDesignProjectStore.deleteProject(appCtx, projectId)
        _uiState.update { it.copy(projects = list) }
        toast("Project deleted")
    }

    fun renameProject(projectId: String, newName: String) {
        val clean = newName.trim().ifBlank { return }
        val target = _uiState.value.projects.firstOrNull { it.id == projectId } ?: return
        val list = FlagsDesignProjectStore.upsertProject(appCtx, target.copy(name = clean))
        _uiState.update {
            it.copy(
                projects = list,
                activeProject = if (it.activeProject.id == projectId) it.activeProject.copy(name = clean) else it.activeProject
            )
        }
    }

    fun duplicateProject(project: FdProject) {
        val copy = project.copy(id = UUID.randomUUID().toString(), name = "${project.name} Copy", updatedAtMs = System.currentTimeMillis())
        val list = FlagsDesignProjectStore.upsertProject(appCtx, copy)
        _uiState.update { it.copy(projects = list) }
    }

    fun toggleProjectFavorite(project: FdProject) {
        val list = FlagsDesignProjectStore.upsertProject(appCtx, project.copy(favorite = !project.favorite))
        _uiState.update { it.copy(projects = list) }
    }

    fun toggleTemplateFavorite(templateId: String) {
        val prefs = _uiState.value.prefs
        val nextSet = if (templateId in prefs.favoriteTemplateIds) prefs.favoriteTemplateIds - templateId else prefs.favoriteTemplateIds + templateId
        val next = prefs.copy(favoriteTemplateIds = nextSet)
        FlagsDesignProjectStore.savePrefs(appCtx, next)
        _uiState.update { it.copy(prefs = next) }
    }

    fun renameActiveProject(newName: String) {
        val clean = newName.trim().ifBlank { return }
        commitEdit("Rename Project") { it.copy(name = clean) }
    }

    // --- Export ---

    fun updateExportConfig(transform: (FdExportConfig) -> FdExportConfig) {
        _uiState.update {
            it.copy(exportState = it.exportState.copy(config = transform(it.exportState.config), errorMessage = null, lastResult = null))
        }
    }

    fun exportToGallery() {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(exportState = it.exportState.copy(isExporting = true, errorMessage = null, lastResult = null)) }
            val res = FlagsDesignRenderAndExportEngine.exportToGallery(appCtx, state.activeProject, state.exportState.config, state.prefs.customFonts)
            res.onSuccess { out ->
                _uiState.update { it.copy(exportState = it.exportState.copy(isExporting = false, lastResult = out)) }
                toast("Saved ${out.format.label} (${out.widthPx}×${out.heightPx})")
            }.onFailure { err ->
                _uiState.update { it.copy(exportState = it.exportState.copy(isExporting = false, errorMessage = err.message ?: "Export failed")) }
            }
        }
    }

    fun exportToSafUri(uri: Uri) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(exportState = it.exportState.copy(isExporting = true, errorMessage = null, lastResult = null)) }
            val res = FlagsDesignRenderAndExportEngine.exportToSafUri(appCtx, state.activeProject, state.exportState.config, uri, state.prefs.customFonts)
            res.onSuccess { out ->
                _uiState.update { it.copy(exportState = it.exportState.copy(isExporting = false, lastResult = out)) }
                toast("Exported ${out.format.label}")
            }.onFailure { err ->
                _uiState.update { it.copy(exportState = it.exportState.copy(isExporting = false, errorMessage = err.message ?: "Export failed")) }
            }
        }
    }

    fun prepareShareExport(onReady: (Uri, String) -> Unit) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(exportState = it.exportState.copy(isExporting = true, errorMessage = null)) }
            val res = FlagsDesignRenderAndExportEngine.saveTempForShare(appCtx, state.activeProject, state.exportState.config, state.prefs.customFonts)
            res.onSuccess { out ->
                _uiState.update { it.copy(exportState = it.exportState.copy(isExporting = false, lastResult = out)) }
                out.uriString?.let { onReady(Uri.parse(it), out.format.mimeType) }
            }.onFailure { err ->
                _uiState.update { it.copy(exportState = it.exportState.copy(isExporting = false, errorMessage = err.message ?: "Share failed")) }
            }
        }
    }

    // --- Live Preview Rendering & Debounced Autosave ---

    private fun scheduleAutosaveAndRender() {
        scheduleRender()
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch(Dispatchers.IO) {
            delay(450)
            FlagsDesignProjectStore.saveRecoverySnapshot(appCtx, _uiState.value.activeProject)
        }
    }

    fun scheduleRender() {
        renderJob?.cancel()
        val snap = _uiState.value
        renderJob = viewModelScope.launch {
            _uiState.update { it.copy(isRenderingPreview = true) }
            val ratio = snap.activeProject.canvas.aspectRatio
            val previewW: Int
            val previewH: Int
            if (ratio >= 1f) {
                previewW = 900
                previewH = (900f / ratio).toInt().coerceIn(240, 1100)
            } else {
                previewH = 1000
                previewW = (1000f * ratio).toInt().coerceIn(240, 960)
            }
            val bmp = FlagsDesignRenderAndExportEngine.renderProject(
                context = appCtx,
                project = snap.activeProject,
                outWidth = previewW,
                outHeight = previewH,
                customFonts = snap.prefs.customFonts,
                isPreview = true,
                beforeCompareOriginal = snap.beforeAfterMode
            )
            _uiState.update { it.copy(previewBitmap = bmp, isRenderingPreview = false) }
        }
    }
}
