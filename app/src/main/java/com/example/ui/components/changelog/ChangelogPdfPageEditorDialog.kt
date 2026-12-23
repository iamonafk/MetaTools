package com.example.ui.components.changelog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ChangelogPdfEngine
import com.example.model.AppScreenTarget
import com.example.model.ChangelogIndicatorKind
import com.example.model.ChangelogPageBlock
import com.example.model.ChangelogPageBlockKind
import com.example.model.ChangelogPageDocument
import com.example.model.ChangelogVisualStyle
import com.example.ui.theme.LocalMetaTheme
import com.example.ui.theme.ScreenThemeScope

/**
 * Full-screen Pre-Export Page Editor & PDF Preview dialog.
 *
 * - Every page is independently editable (headings, descriptions, flags, subflags, notes).
 * - Adding/modifying/removing blocks on Page N never affects any other page or saved template customization.
 * - PDF export ONLY occurs when the user explicitly taps "Export PDF".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChangelogPdfPageEditorDialog(
    pageDocument: ChangelogPageDocument,
    style: ChangelogVisualStyle,
    onSaveChanges: (ChangelogPageDocument) -> Unit,
    onExportPdf: (ChangelogPageDocument, ChangelogVisualStyle) -> Unit,
    onSharePdf: (ChangelogPageDocument, ChangelogVisualStyle) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val theme = LocalMetaTheme.current
            var draftDoc by remember(pageDocument) { mutableStateOf(pageDocument) }
            var currentPageIdx by remember { mutableIntStateOf(0) }
            var previewMode by remember { mutableStateOf(false) }
            var editingBlock by remember { mutableStateOf<ChangelogPageBlock?>(null) }
            var showAddBlockDialog by remember { mutableStateOf(false) }
            var unsavedNotice by remember { mutableStateOf(false) }

            val safeIdx = currentPageIdx.coerceIn(0, (draftDoc.pages.size - 1).coerceAtLeast(0))
            val activePage = draftDoc.pages.getOrNull(safeIdx)

            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("changelog_pdf_page_editor_dialog"),
                color = theme.background
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Top Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(theme.cardContainerColor())
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onDismiss, modifier = Modifier.testTag("pdf_editor_close_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close page editor", tint = theme.textPrimary)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pre-Export Page Editor",
                                color = theme.textPrimary,
                                fontFamily = theme.fontHeading,
                                fontSize = theme.scaledSp(15.5f),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${draftDoc.templateName} • ${draftDoc.mode.shortLabel} • ${draftDoc.pages.size} page(s)${if (unsavedNotice) " • Unsaved edits" else ""}",
                                color = if (unsavedNotice) theme.warningColor else theme.textSecondary,
                                fontSize = theme.scaledSp(11f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { onSharePdf(draftDoc, style) },
                            modifier = Modifier.testTag("pdf_editor_share_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Share PDF", tint = theme.infoColor)
                        }
                    }

                    HorizontalDivider(color = theme.divider)

                    // Page Jump Chips + Mode Switch + Add Page
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(theme.cardContainerColor())
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        draftDoc.pages.forEachIndexed { idx, pg ->
                            val sel = idx == safeIdx
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 36.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (sel) theme.accentContainer else theme.inputBackground)
                                    .border(1.dp, if (sel) theme.accent else theme.border, RoundedCornerShape(6.dp))
                                    .clickable { currentPageIdx = idx }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("pdf_editor_page_chip_${idx + 1}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "P${idx + 1}${if (pg.isModified) "*" else ""}",
                                    color = if (sel) theme.accent else theme.textSecondary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = theme.scaledSp(11f),
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                        TextButton(
                            onClick = {
                                draftDoc = ChangelogPdfEngine.addBlankPage(draftDoc)
                                currentPageIdx = draftDoc.pages.lastIndex
                                unsavedNotice = true
                            },
                            modifier = Modifier.testTag("pdf_editor_add_page_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = theme.accent, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Add Page", color = theme.accent, fontSize = theme.scaledSp(11f))
                        }
                    }

                    HorizontalDivider(color = theme.divider)

                    // Main Content Area
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PageNavRow(
                            currentIndex = safeIdx,
                            totalPages = draftDoc.pages.size,
                            onPrev = { currentPageIdx = (safeIdx - 1).coerceAtLeast(0) },
                            onNext = { currentPageIdx = (safeIdx + 1).coerceAtMost(draftDoc.pages.lastIndex) }
                        )

                        if (activePage != null) {
                            if (previewMode) {
                                // Exact WYSIWYG Page Preview (matches exported PDF!)
                                Text(
                                    text = "PDF Preview — Page ${activePage.pageNumber} of ${draftDoc.pages.size} (${style.pageSize.label})",
                                    color = theme.textSecondary,
                                    fontSize = theme.scaledSp(11f)
                                )
                                ChangelogRenderedPageSheet(
                                    page = activePage,
                                    totalPages = draftDoc.pages.size,
                                    style = style,
                                    versionFallback = draftDoc.version,
                                    enforceAspectRatio = true
                                )
                            } else {
                                // Editable Page Header Card
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(theme.cardRadius))
                                        .background(theme.cardContainerColor())
                                        .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "PAGE ${activePage.pageNumber} HEADING (Independent)",
                                        color = theme.accent,
                                        fontSize = theme.scaledSp(10.5f),
                                        fontWeight = FontWeight.Bold
                                    )
                                    OutlinedTextField(
                                        value = activePage.title,
                                        onValueChange = { newTitle ->
                                            draftDoc = ChangelogPdfEngine.updateSinglePage(draftDoc, activePage.pageNumber) {
                                                it.copy(title = newTitle)
                                            }
                                            unsavedNotice = true
                                        },
                                        label = { Text("Page Title", fontSize = theme.scaledSp(11f)) },
                                        singleLine = true,
                                        colors = theme.outlinedFieldColors(theme.inputBackground),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("pdf_editor_page_title_input")
                                    )
                                    OutlinedTextField(
                                        value = activePage.subtitle,
                                        onValueChange = { newSub ->
                                            draftDoc = ChangelogPdfEngine.updateSinglePage(draftDoc, activePage.pageNumber) {
                                                it.copy(subtitle = newSub)
                                            }
                                            unsavedNotice = true
                                        },
                                        label = { Text("Page Description / Subtitle", fontSize = theme.scaledSp(11f)) },
                                        singleLine = true,
                                        colors = theme.outlinedFieldColors(theme.inputBackground),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                // Add Content Block Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "CONTENT BLOCKS (${activePage.blocks.size})",
                                        color = theme.textSecondary,
                                        fontSize = theme.scaledSp(11f),
                                        fontWeight = FontWeight.Bold
                                    )
                                    OutlinedButton(
                                        onClick = { showAddBlockDialog = true },
                                        shape = RoundedCornerShape(theme.buttonRadius),
                                        modifier = Modifier
                                            .heightIn(min = 40.dp)
                                            .testTag("pdf_editor_add_block_button")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, tint = theme.accent, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Add Block", color = theme.accent, fontSize = theme.scaledSp(11f))
                                    }
                                }

                                // Editable Blocks on THIS page only
                                activePage.blocks.forEach { blk ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(theme.cardRadius))
                                            .background(theme.cardContainerColor())
                                            .border(1.dp, theme.border, RoundedCornerShape(theme.cardRadius))
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = blk.kind.label.uppercase(),
                                                color = when (blk.indicatorKind) {
                                                    ChangelogIndicatorKind.NEW -> theme.successColor
                                                    ChangelogIndicatorKind.UPDATED -> theme.updatedColor
                                                    ChangelogIndicatorKind.REMOVED -> theme.errorColor
                                                    ChangelogIndicatorKind.NONE -> theme.accent
                                                },
                                                fontSize = theme.scaledSp(10f),
                                                fontWeight = FontWeight.Bold
                                            )
                                            Row {
                                                IconButton(
                                                    onClick = { editingBlock = blk },
                                                    modifier = Modifier.testTag("pdf_editor_edit_block_${blk.id}")
                                                ) {
                                                    Icon(Icons.Default.Edit, contentDescription = "Edit block", tint = theme.accent, modifier = Modifier.size(18.dp))
                                                }
                                                IconButton(
                                                    onClick = {
                                                        draftDoc = ChangelogPdfEngine.removeBlockFromPage(draftDoc, activePage.pageNumber, blk.id)
                                                        unsavedNotice = true
                                                    },
                                                    modifier = Modifier.testTag("pdf_editor_delete_block_${blk.id}")
                                                ) {
                                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Remove block", tint = theme.errorColor, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                        Text(
                                            text = if (blk.kind == ChangelogPageBlockKind.CATEGORY_HEADER) {
                                                ChangelogPdfEngine.formatCategoryHeading(blk.primaryText, style)
                                            } else blk.primaryText,
                                            color = theme.textPrimary,
                                            fontWeight = if (blk.kind == ChangelogPageBlockKind.CATEGORY_HEADER) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = theme.scaledSp(12f)
                                        )
                                        blk.secondaryLines.forEach { sec ->
                                            Text(
                                                text = sec,
                                                color = theme.textSecondary,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = theme.scaledSp(10.5f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = theme.divider)

                    // Required Bottom Controls: Save Changes | Preview | Export PDF
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(theme.cardContainerColor())
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onSaveChanges(draftDoc)
                                unsavedNotice = false
                            },
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("pdf_editor_save_changes_button")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, tint = theme.accent, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Save Changes", color = theme.accent, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = { previewMode = !previewMode },
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("pdf_editor_preview_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (previewMode) Icons.Default.Edit else Icons.Default.Preview,
                                contentDescription = null,
                                tint = theme.infoColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (previewMode) "Edit Page" else "Preview",
                                color = theme.infoColor,
                                fontSize = theme.scaledSp(12f),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Button(
                            onClick = {
                                onSaveChanges(draftDoc)
                                onExportPdf(draftDoc, style)
                            },
                            colors = theme.primaryButtonColors(),
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("pdf_editor_export_pdf_button")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Export PDF", fontSize = theme.scaledSp(12f), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Edit Single Block Modal
            editingBlock?.let { blk ->
                var primaryDraft by remember(blk.id) { mutableStateOf(blk.primaryText) }
                var secondaryDraft by remember(blk.id) { mutableStateOf(blk.secondaryLines.joinToString("\n")) }
                AlertDialog(
                    onDismissRequest = { editingBlock = null },
                    containerColor = theme.dialog,
                    titleContentColor = theme.textPrimary,
                    title = { Text("Edit ${blk.kind.label}", fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(15f)) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = primaryDraft,
                                onValueChange = { primaryDraft = it },
                                label = { Text("Primary Text", fontSize = theme.scaledSp(11f)) },
                                minLines = 1,
                                maxLines = 6,
                                colors = theme.outlinedFieldColors(theme.inputBackground),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pdf_editor_block_primary_input")
                            )
                            OutlinedTextField(
                                value = secondaryDraft,
                                onValueChange = { secondaryDraft = it },
                                label = { Text("Detail Lines (one per line: ID, Index, Value)", fontSize = theme.scaledSp(11f)) },
                                minLines = 2,
                                maxLines = 8,
                                colors = theme.outlinedFieldColors(theme.inputBackground),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pdf_editor_block_secondary_input")
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val targetPageNum = activePage?.pageNumber ?: 1
                                val secs = secondaryDraft.lines().map { it.trim() }.filter { it.isNotEmpty() }
                                draftDoc = ChangelogPdfEngine.updateBlockOnPage(
                                    draftDoc, targetPageNum, blk.id, primaryDraft, secs
                                )
                                unsavedNotice = true
                                editingBlock = null
                            },
                            colors = theme.primaryButtonColors(),
                            modifier = Modifier.testTag("pdf_editor_block_save_button")
                        ) { Text("Update") }
                    },
                    dismissButton = {
                        TextButton(onClick = { editingBlock = null }) { Text("Cancel", color = theme.textSecondary) }
                    }
                )
            }

            // Add Block Modal
            if (showAddBlockDialog && activePage != null) {
                var selectedKind by remember { mutableStateOf(ChangelogPageBlockKind.CUSTOM_NOTE) }
                var textDraft by remember { mutableStateOf("") }
                var extraDraft by remember { mutableStateOf("") }
                var indicatorDraft by remember { mutableStateOf(ChangelogIndicatorKind.NONE) }

                AlertDialog(
                    onDismissRequest = { showAddBlockDialog = false },
                    containerColor = theme.dialog,
                    titleContentColor = theme.textPrimary,
                    title = { Text("Add Block to Page ${activePage.pageNumber}", fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(15f)) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    ChangelogPageBlockKind.CATEGORY_HEADER,
                                    ChangelogPageBlockKind.ENTRY,
                                    ChangelogPageBlockKind.SUB_ENTRY,
                                    ChangelogPageBlockKind.CUSTOM_NOTE
                                ).forEach { k ->
                                    val sel = selectedKind == k
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (sel) theme.accentContainer else theme.inputBackground)
                                            .border(1.dp, if (sel) theme.accent else theme.border, RoundedCornerShape(6.dp))
                                            .clickable { selectedKind = k }
                                            .padding(horizontal = 8.dp, vertical = 5.dp)
                                    ) {
                                        Text(k.label, color = if (sel) theme.accent else theme.textSecondary, fontSize = theme.scaledSp(10.5f))
                                    }
                                }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                ChangelogIndicatorKind.entries.forEach { ind ->
                                    val sel = indicatorDraft == ind
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (sel) theme.infoContainer else theme.inputBackground)
                                            .border(1.dp, if (sel) theme.infoColor else theme.border, RoundedCornerShape(6.dp))
                                            .clickable { indicatorDraft = ind }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(ind.name, color = if (sel) theme.infoColor else theme.textSecondary, fontSize = theme.scaledSp(10f))
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = textDraft,
                                onValueChange = { textDraft = it },
                                label = { Text("Content", fontSize = theme.scaledSp(11f)) },
                                minLines = 2,
                                colors = theme.outlinedFieldColors(theme.inputBackground),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = extraDraft,
                                onValueChange = { extraDraft = it },
                                label = { Text("Detail Lines (optional, 1 per line)", fontSize = theme.scaledSp(11f)) },
                                minLines = 1,
                                maxLines = 4,
                                colors = theme.outlinedFieldColors(theme.inputBackground),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                if (textDraft.isNotBlank()) {
                                    draftDoc = ChangelogPdfEngine.addBlockToPage(
                                        doc = draftDoc,
                                        pageNumber = activePage.pageNumber,
                                        kind = selectedKind,
                                        primaryText = textDraft.trim(),
                                        secondaryLines = extraDraft.lines().map { it.trim() }.filter { it.isNotEmpty() },
                                        indicatorKind = indicatorDraft
                                    )
                                    unsavedNotice = true
                                }
                                showAddBlockDialog = false
                            },
                            colors = theme.primaryButtonColors()
                        ) { Text("Add") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAddBlockDialog = false }) { Text("Cancel", color = theme.textSecondary) }
                    }
                )
            }
        }
    }
}
