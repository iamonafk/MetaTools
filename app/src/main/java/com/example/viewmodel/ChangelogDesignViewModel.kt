package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChangelogDesignStorage
import com.example.data.ChangelogPdfEngine
import com.example.model.ChangelogDesignRegistry
import com.example.model.ChangelogDesignTemplate
import com.example.model.ChangelogDocument
import com.example.model.ChangelogMode
import com.example.model.ChangelogPageBlockKind
import com.example.model.ChangelogPageDocument
import com.example.model.ChangelogSeparateSection
import com.example.model.ChangelogTemplateConfig
import com.example.model.ChangelogVisualStyle
import com.example.model.ExportCenterCardData
import com.example.model.ChangelogIndicatorKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class ChangelogDesignEvent {
    data class Toast(val message: String) : ChangelogDesignEvent()
    data class SharePdf(val uri: Uri, val title: String) : ChangelogDesignEvent()
}

/**
 * Activity-scoped ViewModel managing:
 * - Scalable design templates (Template 1, GG Template / T2, and any future registered templates)
 * - Dual changelog modes (Separate Changelogs vs Merged Changelogs)
 * - Independent persistent per-template visual customizations
 * - Pre-export page-by-page editing state & binary PDF export/share
 */
class ChangelogDesignViewModel(application: Application) : AndroidViewModel(application) {

    private val _events = MutableSharedFlow<ChangelogDesignEvent>()
    val events: SharedFlow<ChangelogDesignEvent> = _events.asSharedFlow()

    private val _availableDesignTemplates = MutableStateFlow(ChangelogDesignRegistry.allTemplates())
    val availableDesignTemplates: StateFlow<List<ChangelogDesignTemplate>> = _availableDesignTemplates.asStateFlow()

    private val _activeDesignTemplateId = MutableStateFlow(ChangelogDesignRegistry.TEMPLATE_1_ID)
    val activeDesignTemplateId: StateFlow<String> = _activeDesignTemplateId.asStateFlow()

    private val _changelogMode = MutableStateFlow(ChangelogMode.MERGED)
    val changelogMode: StateFlow<ChangelogMode> = _changelogMode.asStateFlow()

    private val _separateSection = MutableStateFlow(ChangelogSeparateSection.NEW)
    val separateSection: StateFlow<ChangelogSeparateSection> = _separateSection.asStateFlow()

    // Independent customization map keyed strictly by template.id
    private val _customizationsByTemplateId = MutableStateFlow<Map<String, ChangelogVisualStyle>>(emptyMap())
    val customizationsByTemplateId: StateFlow<Map<String, ChangelogVisualStyle>> = _customizationsByTemplateId.asStateFlow()

    // Working page-by-page document for the pre-export editor (isolated from template customizations!)
    private val _activePageDocument = MutableStateFlow<ChangelogPageDocument?>(null)
    val activePageDocument: StateFlow<ChangelogPageDocument?> = _activePageDocument.asStateFlow()

    // Pending PDF awaiting user-chosen SAF destination URI
    private var pendingExportPageDoc: ChangelogPageDocument? = null
    private var pendingExportStyle: ChangelogVisualStyle? = null

    init {
        val ctx = getApplication<Application>()
        _availableDesignTemplates.value = ChangelogDesignRegistry.allTemplates()
        _activeDesignTemplateId.value = ChangelogDesignStorage.loadActiveTemplateId(ctx)
        _changelogMode.value = ChangelogDesignStorage.loadActiveMode(ctx)
        _separateSection.value = ChangelogDesignStorage.loadActiveSeparateSection(ctx)
        _customizationsByTemplateId.value = ChangelogDesignStorage.loadAllCustomizations(ctx)
    }

    fun activeDesignTemplate(): ChangelogDesignTemplate =
        ChangelogDesignRegistry.getById(_activeDesignTemplateId.value)

    fun styleForTemplate(templateId: String): ChangelogVisualStyle {
        val tpl = ChangelogDesignRegistry.getById(templateId)
        return _customizationsByTemplateId.value[templateId] ?: tpl.defaultStyle
    }

    fun activeStyle(): ChangelogVisualStyle = styleForTemplate(_activeDesignTemplateId.value)

    fun refreshTemplates() {
        val all = ChangelogDesignRegistry.allTemplates()
        _availableDesignTemplates.value = all
        val ctx = getApplication<Application>()
        val updated = _customizationsByTemplateId.value.toMutableMap()
        all.forEach { tpl ->
            if (!updated.containsKey(tpl.id)) {
                updated[tpl.id] = ChangelogDesignStorage.loadCustomization(ctx, tpl)
            }
        }
        _customizationsByTemplateId.value = updated
    }

    fun selectDesignTemplate(templateId: String) {
        val all = ChangelogDesignRegistry.allTemplates()
        _availableDesignTemplates.value = all
        val tpl = all.firstOrNull { it.id == templateId } ?: return
        _activeDesignTemplateId.value = tpl.id
        ChangelogDesignStorage.saveActiveTemplateId(getApplication(), tpl.id)
        // Ensure customization slot exists independently for future templates too
        if (!_customizationsByTemplateId.value.containsKey(tpl.id)) {
            val loaded = ChangelogDesignStorage.loadCustomization(getApplication(), tpl)
            _customizationsByTemplateId.value = _customizationsByTemplateId.value + (tpl.id to loaded)
        }
    }

    fun selectChangelogMode(mode: ChangelogMode) {
        _changelogMode.value = mode
        ChangelogDesignStorage.saveActiveMode(getApplication(), mode)
        // Note: NEVER resets saved template customizations!
    }

    fun selectSeparateSection(section: ChangelogSeparateSection) {
        _separateSection.value = section
        ChangelogDesignStorage.saveActiveSeparateSection(getApplication(), section)
    }

    /**
     * Persists customization strictly for [templateId] without affecting any other template.
     */
    fun saveTemplateCustomization(templateId: String, style: ChangelogVisualStyle, showToast: Boolean = true) {
        ChangelogDesignStorage.saveCustomization(getApplication(), templateId, style)
        _customizationsByTemplateId.value = _customizationsByTemplateId.value + (templateId to style)
        if (showToast) {
            val name = ChangelogDesignRegistry.getById(templateId).name
            viewModelScope.launch { _events.emit(ChangelogDesignEvent.Toast("Saved $name customization")) }
        }
    }

    /**
     * Restores ONLY the selected template to its original default design.
     */
    fun resetTemplateCustomization(templateId: String) {
        val tpl = ChangelogDesignRegistry.getById(templateId)
        val restored = ChangelogDesignStorage.resetCustomizationToDefault(getApplication(), tpl)
        _customizationsByTemplateId.value = _customizationsByTemplateId.value + (templateId to restored)
        viewModelScope.launch {
            _events.emit(ChangelogDesignEvent.Toast("Reset ${tpl.name} to default"))
        }
    }

    fun openPageEditorForDocument(
        doc: ChangelogDocument,
        templateConfig: ChangelogTemplateConfig,
        overrideMode: ChangelogMode? = null,
        overrideSection: ChangelogSeparateSection? = null
    ) {
        val tpl = activeDesignTemplate()
        val style = styleForTemplate(tpl.id)
        val mode = overrideMode ?: _changelogMode.value
        val section = overrideSection ?: _separateSection.value
        val paged = ChangelogPdfEngine.buildPagedDocument(
            doc = doc,
            templateConfig = templateConfig,
            designTemplate = tpl,
            style = style,
            mode = mode,
            separateSection = section
        )
        _activePageDocument.value = paged
    }

    fun openPageEditorForCard(card: ExportCenterCardData) {
        val tpl = activeDesignTemplate()
        val style = styleForTemplate(tpl.id)
        val paged = ChangelogPdfEngine.buildPagedDocumentFromCard(
            card = card,
            designTemplate = tpl,
            style = style
        )
        _activePageDocument.value = paged
    }

    fun closePageEditor() {
        _activePageDocument.value = null
    }

    fun updatePageBlock(
        pageNumber: Int,
        blockId: String,
        newPrimaryText: String,
        newSecondaryLines: List<String>
    ) {
        val current = _activePageDocument.value ?: return
        _activePageDocument.value = ChangelogPdfEngine.updateBlockOnPage(
            current, pageNumber, blockId, newPrimaryText, newSecondaryLines
        )
    }

    fun updatePageHeader(pageNumber: Int, newTitle: String, newSubtitle: String) {
        val current = _activePageDocument.value ?: return
        _activePageDocument.value = ChangelogPdfEngine.updateSinglePage(current, pageNumber) { p ->
            p.copy(title = newTitle, subtitle = newSubtitle)
        }
    }

    fun addBlockToCurrentPage(
        pageNumber: Int,
        kind: ChangelogPageBlockKind,
        primaryText: String,
        secondaryLines: List<String> = emptyList(),
        indicatorKind: ChangelogIndicatorKind = ChangelogIndicatorKind.NONE
    ) {
        val current = _activePageDocument.value ?: return
        _activePageDocument.value = ChangelogPdfEngine.addBlockToPage(
            current, pageNumber, kind, primaryText, secondaryLines, indicatorKind
        )
    }

    fun removeBlockFromCurrentPage(pageNumber: Int, blockId: String) {
        val current = _activePageDocument.value ?: return
        _activePageDocument.value = ChangelogPdfEngine.removeBlockFromPage(current, pageNumber, blockId)
    }

    fun addBlankPageToEditor() {
        val current = _activePageDocument.value ?: return
        _activePageDocument.value = ChangelogPdfEngine.addBlankPage(current)
    }

    /**
     * Saves user edits to the active page-by-page document without resetting it
     * or altering any saved template customization.
     */
    fun saveEditedPageDocument(pageDoc: ChangelogPageDocument, showToast: Boolean = true) {
        _activePageDocument.value = pageDoc
        pendingExportPageDoc = pageDoc
        if (showToast) {
            viewModelScope.launch { _events.emit(ChangelogDesignEvent.Toast("Saved page edits")) }
        }
    }

    fun stagePageDocumentForPdfExport(pageDoc: ChangelogPageDocument, style: ChangelogVisualStyle): String {
        pendingExportPageDoc = pageDoc
        pendingExportStyle = style
        return ChangelogPdfEngine.suggestedPdfFileName(
            application = pageDoc.application,
            version = pageDoc.version,
            mode = pageDoc.mode,
            separateSection = pageDoc.separateSection
        )
    }

    fun writePendingPdfToUri(destinationUri: Uri) {
        val pageDoc = pendingExportPageDoc ?: return
        val style = pendingExportStyle ?: styleForTemplate(pageDoc.templateId)
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    ctx.contentResolver.openOutputStream(destinationUri, "w")?.use { out ->
                        ChangelogPdfEngine.renderPdfToOutputStream(pageDoc, style, out)
                    } ?: error("Unable to open destination file.")
                }
            }
            if (result.isSuccess) {
                _events.emit(ChangelogDesignEvent.Toast("Exported PDF successfully"))
            } else {
                val msg = result.exceptionOrNull()?.message ?: "PDF export failed"
                _events.emit(ChangelogDesignEvent.Toast("PDF export failed: $msg"))
            }
            pendingExportPageDoc = null
            pendingExportStyle = null
        }
    }

    fun sharePdfForPageDocument(pageDoc: ChangelogPageDocument, style: ChangelogVisualStyle) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val fileName = ChangelogPdfEngine.suggestedPdfFileName(
                        application = pageDoc.application,
                        version = pageDoc.version,
                        mode = pageDoc.mode,
                        separateSection = pageDoc.separateSection
                    )
                    ChangelogPdfEngine.writePdfShareTempFile(ctx, fileName, pageDoc, style)
                }
            }
            result.onSuccess { uri ->
                _events.emit(ChangelogDesignEvent.SharePdf(uri, "Share Changelog PDF"))
            }.onFailure { err ->
                _events.emit(ChangelogDesignEvent.Toast("PDF share failed: ${err.message}"))
            }
        }
    }

    /**
     * Convenience helper for emitting simple user feedback toasts without duplicating logic.
     */
    fun emitToast(message: String) {
        viewModelScope.launch { _events.emit(ChangelogDesignEvent.Toast(message)) }
    }
}
