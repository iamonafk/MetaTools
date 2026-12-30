package com.example.ui.screens.pdfdoc

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.pdfdoc.PdfDocStore
import com.example.model.PdfDocToolId
import com.example.ui.screens.tools.ToolStatusBanner
import com.example.ui.theme.LocalMetaTheme
import java.util.Locale

fun PdfDocToolIcon(toolId: PdfDocToolId): ImageVector = when (toolId) {
    PdfDocToolId.PDF_READER_PRO -> Icons.Default.PictureAsPdf
    PdfDocToolId.PDF_EDITOR -> Icons.Default.Edit
    PdfDocToolId.PDF_MERGER -> Icons.Default.MergeType
    PdfDocToolId.PDF_SPLITTER -> Icons.Default.ViewAgenda
    PdfDocToolId.PDF_COMPRESSOR -> Icons.Default.Compress
    PdfDocToolId.PDF_TO_WORD, PdfDocToolId.WORD_TO_PDF, PdfDocToolId.DOC_FORMAT_CONVERTER -> Icons.Default.SwapHoriz
    PdfDocToolId.PDF_TO_IMAGE, PdfDocToolId.IMAGE_TO_PDF -> Icons.Default.Image
    PdfDocToolId.PDF_PAGE_ORGANIZER -> Icons.Default.ViewAgenda
    PdfDocToolId.PDF_PROTECTION_MANAGER -> Icons.Default.Lock
    PdfDocToolId.PDF_SIGN_STAMP -> Icons.Default.Draw
    PdfDocToolId.PDF_OCR_SCANNER, PdfDocToolId.DOCUMENT_SCANNER -> Icons.Default.DocumentScanner
    PdfDocToolId.PDF_TEXT_EXTRACTOR, PdfDocToolId.TXT_MANAGER -> Icons.Default.TextFields
    PdfDocToolId.PDF_TABLE_EXTRACTOR -> Icons.Default.TableChart
    PdfDocToolId.DOCX_EDITOR, PdfDocToolId.MARKDOWN_EDITOR, PdfDocToolId.DOC_TEMPLATE_MAKER -> Icons.Default.Description
    PdfDocToolId.PDF_COMPARE -> Icons.Default.CompareArrows
    PdfDocToolId.PDF_METADATA_EDITOR -> Icons.Default.Info
    PdfDocToolId.PDF_WATERMARK_STUDIO -> Icons.Default.WaterDrop
    PdfDocToolId.DOC_FILE_MANAGER -> Icons.Default.FolderOpen
}

@Composable
fun PdfDocToolScaffold(
    toolId: PdfDocToolId,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    isBusy: Boolean = false,
    busyLabel: String = "Processing locally…",
    statusMessage: String? = null,
    errorMessage: String? = null,
    onDismissMessages: () -> Unit = {},
    scrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val store = remember(context) { PdfDocStore(context) }
    var isFav by remember { mutableStateOf(toolId.key in store.loadPrefs().favoriteToolKeys) }
    var showHelp by remember { mutableStateOf(false) }

    LaunchedEffect(toolId) {
        store.recordToolOpened(context, toolId.key)
    }

    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(theme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(theme.surface)
                .border(0.5.dp, theme.border)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("btn_pdf_back_${toolId.key}")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Tools", tint = theme.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    toolId.title,
                    color = theme.textPrimary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(15.5f),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${toolId.group.label} • Offline",
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(11f),
                    maxLines = 1
                )
            }
            IconButton(onClick = {
                val updated = store.toggleFavoriteTool(toolId.key)
                isFav = toolId.key in updated.favoriteToolKeys
            }) {
                Icon(
                    imageVector = if (isFav) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = "Favorite tool",
                    tint = if (isFav) Color(0xFFFFC107) else theme.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = { showHelp = true }) {
                Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = "Tool capabilities", tint = theme.textSecondary, modifier = Modifier.size(20.dp))
            }
        }

        val bodyMod = if (scrollable) {
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = theme.screenHorizontalPadding, vertical = 12.dp)
        } else {
            Modifier
                .fillMaxSize()
                .padding(horizontal = theme.screenHorizontalPadding, vertical = 12.dp)
        }

        Column(
            modifier = bodyMod,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isBusy) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(theme.accentContainer)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = theme.accent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    Text(busyLabel, color = theme.textPrimary, fontSize = 13.sp)
                }
            }
            AnimatedVisibility(visible = !statusMessage.isNullOrBlank()) {
                ToolStatusBanner(statusMessage.orEmpty(), isError = false, onDismiss = onDismissMessages)
            }
            AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
                ToolStatusBanner(errorMessage.orEmpty(), isError = true, onDismiss = onDismissMessages)
            }
            content()
            Spacer(Modifier.height(20.dp))
        }
    }

    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            containerColor = theme.surface,
            title = { Text(toolId.title, color = theme.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(toolId.subtitle, color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text(toolId.capabilitySummary, color = theme.textSecondary, fontSize = 12.5.sp, lineHeight = 18.sp)
                    Text("All processing runs locally on your device via Android SAF. Original files are preserved unless you overwrite them.", color = theme.accent, fontSize = 11.5.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { showHelp = false }) { Text("Got it", color = theme.accent) }
            }
        )
    }
}

fun formatDocBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
}

@Composable
fun PdfDocToolsRouter(
    toolId: PdfDocToolId,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialPdfUri: android.net.Uri? = null,
    initialPdfRequestId: Long = 0L
) {
    when (toolId) {
        PdfDocToolId.PDF_READER_PRO -> PdfReaderProScreen(
            toolId = toolId,
            onBack = onBack,
            modifier = modifier,
            initialPdfUri = initialPdfUri,
            initialPdfRequestId = initialPdfRequestId
        )
        PdfDocToolId.PDF_EDITOR -> PdfEditorScreen(toolId, onBack, modifier)
        PdfDocToolId.PDF_SIGN_STAMP -> PdfSignStampScreen(toolId, onBack, modifier)
        PdfDocToolId.PDF_COMPARE -> PdfCompareScreen(toolId, onBack, modifier)

        PdfDocToolId.PDF_MERGER -> PdfMergerScreen(toolId, onBack, modifier)
        PdfDocToolId.PDF_SPLITTER -> PdfSplitterScreen(toolId, onBack, modifier)
        PdfDocToolId.PDF_COMPRESSOR -> PdfCompressorScreen(toolId, onBack, modifier)
        PdfDocToolId.PDF_PAGE_ORGANIZER -> PdfPageOrganizerScreen(toolId, onBack, modifier)
        PdfDocToolId.PDF_PROTECTION_MANAGER -> PdfProtectionScreen(toolId, onBack, modifier)
        PdfDocToolId.PDF_METADATA_EDITOR -> PdfMetadataScreen(toolId, onBack, modifier)
        PdfDocToolId.PDF_WATERMARK_STUDIO -> PdfWatermarkScreen(toolId, onBack, modifier)

        PdfDocToolId.PDF_TO_WORD -> PdfToWordScreen(toolId, onBack, modifier)
        PdfDocToolId.WORD_TO_PDF -> WordToPdfScreen(toolId, onBack, modifier)
        PdfDocToolId.PDF_TO_IMAGE -> PdfToImageScreen(toolId, onBack, modifier)
        PdfDocToolId.IMAGE_TO_PDF -> ImageToPdfScreen(toolId, onBack, modifier)
        PdfDocToolId.PDF_OCR_SCANNER -> PdfOcrScannerScreen(toolId, onBack, modifier)
        PdfDocToolId.PDF_TEXT_EXTRACTOR -> PdfTextExtractorScreen(toolId, onBack, modifier)
        PdfDocToolId.PDF_TABLE_EXTRACTOR -> PdfTableExtractorScreen(toolId, onBack, modifier)
        PdfDocToolId.DOCUMENT_SCANNER -> DocumentScannerScreen(toolId, onBack, modifier)
        PdfDocToolId.DOCX_EDITOR -> DocxEditorScreen(toolId, onBack, modifier)
        PdfDocToolId.TXT_MANAGER -> TxtManagerScreen(toolId, onBack, modifier)
        PdfDocToolId.MARKDOWN_EDITOR -> MarkdownEditorScreen(toolId, onBack, modifier)
        PdfDocToolId.DOC_FORMAT_CONVERTER -> DocFormatConverterScreen(toolId, onBack, modifier)
        PdfDocToolId.DOC_TEMPLATE_MAKER -> DocTemplateMakerScreen(toolId, onBack, modifier)
        PdfDocToolId.DOC_FILE_MANAGER -> DocFileManagerScreen(toolId, onBack, modifier)
    }
}
