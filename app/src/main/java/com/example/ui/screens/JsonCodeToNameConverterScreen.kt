package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BatchControlSignal
import com.example.data.ClipboardReadResult
import com.example.data.ClipboardWriteResult
import com.example.data.CodeToNameAdvancedEngine
import com.example.data.JsonCodeToNameEngine
import com.example.data.MappingIndex
import com.example.data.MetaToolsSharedUtils
import com.example.data.RecentFileEntry
import com.example.data.RecentOperationEntry
import com.example.data.SafeClipboardHelper
import com.example.data.StreamingJsonIo
import com.example.data.perf.OperationProgressState
import com.example.data.perf.PerformanceDiagnosticsManager
import com.example.data.perf.ProcessingStage
import com.example.model.AdvancedCodeToNameResult
import com.example.model.BatchConversionItem
import com.example.model.BatchItemStatus
import com.example.model.CodeToNameConversionOptions
import com.example.model.CodeToNameMappingSource
import com.example.model.CodeToNameRecoveryDraft
import com.example.model.CodeToNameResult
import com.example.model.ConversionDirection
import com.example.model.ConversionHistoryItem
import com.example.model.ConvertedEntryFilter
import com.example.model.ConvertedUniversalFlag
import com.example.model.JsonFormatDetectionReport
import com.example.model.JsonFormatStyle
import com.example.model.JsonIndentOption
import com.example.model.ManualCodeCorrection
import com.example.model.UniversalFlag
import com.example.model.UnmappedCodeItem
import com.example.ui.components.BannerTone
import com.example.ui.components.CodeToNameBatchQueueCard
import com.example.ui.components.CodeToNameConfidenceAndVerificationCard
import com.example.ui.components.CodeToNameConversionOptionsCard
import com.example.ui.components.CodeToNameFormatDetectionCard
import com.example.ui.components.CodeToNameManualOverridesCard
import com.example.ui.components.OperationProgressBanner
import com.example.ui.components.QuickTextExportModal
import com.example.ui.components.RecentActivityDrawerCard
import com.example.ui.components.ToolEmptyStateCard
import com.example.ui.components.ToolSubTabItem
import com.example.ui.components.ToolSubTabStrip
import com.example.ui.components.ValidationNoticeBanner
import androidx.compose.ui.graphics.toArgb
import com.example.data.theme.ThemeColorMath
import com.example.model.AppScreenTarget
import com.example.ui.theme.LocalMetaTheme
import com.example.ui.theme.ResolvedMetaTheme
import com.example.ui.theme.ScreenThemeScope
import com.example.viewmodel.MetaToolsViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

enum class ConverterViewTab {
    INPUT_JSON,
    CONVERTED_JSON,
    SIDE_BY_SIDE,
    DIFF_VIEW
}

enum class CodeToNameSubTab {
    SINGLE,
    BATCH,
    OVERRIDES_DIFF,
    RECENT
}

@Composable
fun JsonCodeToNameConverterScreen(
    viewModel: MetaToolsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("code_to_name_prefs", Context.MODE_PRIVATE) }

    // State
    var activeSubTab by remember { mutableStateOf(CodeToNameSubTab.SINGLE) }
    var inputJsonText by remember { mutableStateOf("") }
    var importedFileName by remember { mutableStateOf("backup.json") }
    var selectedMappingSource by remember { mutableStateOf(CodeToNameMappingSource.BUILT_IN) }
    var conversionDirection by remember { mutableStateOf(ConversionDirection.CODE_TO_NAME) }
    var formatStyle by remember { mutableStateOf(JsonFormatStyle.PRETTY) }
    var indentOption by remember { mutableStateOf(JsonIndentOption.TWO_SPACES) }
    var viewTab by remember { mutableStateOf(ConverterViewTab.CONVERTED_JSON) }
    var isConverting by remember { mutableStateOf(false) }
    var entryProgressProcessed by remember { mutableIntStateOf(0) }
    var entryProgressTotal by remember { mutableIntStateOf(0) }
    var conversionResult by remember { mutableStateOf<CodeToNameResult?>(null) }
    var advancedResult by remember { mutableStateOf<AdvancedCodeToNameResult?>(null) }
    var searchConvertedQuery by remember { mutableStateOf("") }
    var previewSearchQuery by remember { mutableStateOf("") }
    var entryFilter by remember { mutableStateOf(ConvertedEntryFilter.ALL) }
    var filteredConvertedFlags by remember { mutableStateOf<List<ConvertedUniversalFlag>>(emptyList()) }
    var convertedVisibleLimit by remember { mutableIntStateOf(60) }
    var validationReport by remember { mutableStateOf<MetaToolsSharedUtils.JsonValidationReport?>(null) }

    // Shared Mapping Index State
    var builtInIndex by remember { mutableStateOf<MappingIndex?>(null) }
    var customIndex by remember { mutableStateOf<MappingIndex?>(null) }
    var localImportedIndex by remember { mutableStateOf<MappingIndex?>(null) }
    var localImportedFileName by remember { mutableStateOf<String?>(null) }
    var builtInFlags by remember { mutableStateOf<List<UniversalFlag>>(emptyList()) }
    var customFlags by remember { mutableStateOf<List<UniversalFlag>>(emptyList()) }
    var localImportedFlags by remember { mutableStateOf<List<UniversalFlag>>(emptyList()) }
    var activeMappingFlags by remember { mutableStateOf<List<UniversalFlag>>(emptyList()) }
    val hasCustomMapping by viewModel.hasCustomMapping.collectAsStateWithLifecycle()
    var detectionReport by remember { mutableStateOf<JsonFormatDetectionReport?>(null) }
    var conversionOptions by remember { mutableStateOf(CodeToNameConversionOptions()) }
    var showAdvancedOptions by remember { mutableStateOf(false) }
    var manualCorrections by remember { mutableStateOf<List<ManualCodeCorrection>>(emptyList()) }
    var recoveryDraft by remember { mutableStateOf<CodeToNameRecoveryDraft?>(null) }
    var draftBannerDismissed by remember { mutableStateOf(false) }

    var activeJob by remember { mutableStateOf<Job?>(null) }
    var operationProgress by remember { mutableStateOf<OperationProgressState?>(null) }

    // Batch Queue State
    var batchQueue by remember { mutableStateOf<List<BatchConversionItem>>(emptyList()) }
    var isBatchRunning by remember { mutableStateOf(false) }
    val batchSignal = remember { BatchControlSignal() }
    val isBatchPaused by batchSignal.isPaused.collectAsStateWithLifecycle()
    var pendingBatchExportItem by remember { mutableStateOf<BatchConversionItem?>(null) }

    // Recent Files & Operations
    var recentFiles by remember { mutableStateOf<List<RecentFileEntry>>(emptyList()) }
    var recentOps by remember { mutableStateOf<List<RecentOperationEntry>>(emptyList()) }

    // Modals
    var showUnmappedReportDialog by remember { mutableStateOf(false) }
    var showLookupDialog by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var exportFileNameInput by remember { mutableStateOf("Askxtylishh_Named_Backup") }
    var validationNotice by remember { mutableStateOf<String?>(null) }
    var quickExportTitle by remember { mutableStateOf<String?>(null) }
    var quickExportContent by remember { mutableStateOf("") }
    var quickExportSuggestedFile by remember { mutableStateOf("metatools_report.json") }

    BackHandler {
        onBack()
    }

    suspend fun refreshRecentActivity() {
        withContext(Dispatchers.IO) {
            recentFiles = MetaToolsSharedUtils.getRecentFiles(context, "code_to_name")
            recentOps = MetaToolsSharedUtils.getRecentOperations(context, "code_to_name")
        }
    }

    // Load both Built-in & Custom MappingIndexes + manual overrides + draft + recent off-Main
    LaunchedEffect(hasCustomMapping) {
        val biIdx = viewModel.getMappingIndexByType(useCustom = false)
        val cuIdx = if (hasCustomMapping) viewModel.getMappingIndexByType(useCustom = true) else null
        builtInIndex = biIdx
        customIndex = cuIdx
        builtInFlags = biIdx.flags
        customFlags = cuIdx?.flags ?: emptyList()
        activeMappingFlags = when (selectedMappingSource) {
            CodeToNameMappingSource.IMPORTED_LOCAL -> localImportedIndex?.flags?.takeIf { it.isNotEmpty() } ?: biIdx.flags
            CodeToNameMappingSource.CUSTOM -> cuIdx?.flags?.takeIf { it.isNotEmpty() } ?: biIdx.flags
            CodeToNameMappingSource.BUILT_IN -> biIdx.flags
        }
        withContext(Dispatchers.IO) {
            manualCorrections = CodeToNameAdvancedEngine.loadManualCorrections(context)
            recoveryDraft = CodeToNameAdvancedEngine.loadRecoveryDraft(context)
        }
        refreshRecentActivity()
    }

    // Converter-scoped local SAF JSON mapping import (never touches global mapping)
    val localMappingPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    val desc = withContext(Dispatchers.IO) {
                        StreamingJsonIo.querySafFileDescriptor(context, uri, "local_mapping.json")
                    }
                    val parsedIndex = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            val flags = com.example.data.MappingIndexService.parseFlagsStreaming(stream)
                            if (flags.isEmpty()) {
                                throw IllegalArgumentException("Selected JSON file contains no valid MetaConfig flags.")
                            }
                            MappingIndex.build(
                                flags = flags,
                                sourceName = desc.displayName,
                                isCustom = true,
                                fingerprint = "local_${desc.displayName}_${flags.size}_${desc.byteSize}",
                                byteSize = desc.byteSize
                            )
                        } ?: throw IllegalStateException("Could not open the selected file.")
                    }
                    localImportedIndex = parsedIndex
                    localImportedFlags = parsedIndex.flags
                    localImportedFileName = desc.displayName
                    selectedMappingSource = CodeToNameMappingSource.IMPORTED_LOCAL
                    Toast.makeText(
                        context,
                        "Loaded ${desc.displayName} (${parsedIndex.flags.size} flags) for this converter",
                        Toast.LENGTH_SHORT
                    ).show()
                } catch (e: Exception) {
                    Toast.makeText(
                        context,
                        "Import failed: ${e.message ?: "Invalid mapping JSON"}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    LaunchedEffect(selectedMappingSource, builtInFlags, customFlags, localImportedFlags) {
        activeMappingFlags = when (selectedMappingSource) {
            CodeToNameMappingSource.IMPORTED_LOCAL -> localImportedFlags.ifEmpty { builtInFlags }
            CodeToNameMappingSource.CUSTOM -> customFlags.ifEmpty { builtInFlags }
            CodeToNameMappingSource.BUILT_IN -> builtInFlags
        }
    }

    // Debounced smart format & mapping match-rate detection off-Main
    LaunchedEffect(inputJsonText, builtInIndex, customIndex) {
        val text = inputJsonText
        if (text.isBlank()) {
            detectionReport = null
            return@LaunchedEffect
        }
        delay(350L)
        val report = withContext(Dispatchers.Default) {
            ensureActive()
            CodeToNameAdvancedEngine.analyzeInputJson(
                inputJson = text,
                builtInFlags = builtInFlags,
                customFlags = customFlags,
                builtInIndex = builtInIndex,
                customIndex = customIndex
            )
        }
        detectionReport = report
        withContext(Dispatchers.IO) {
            CodeToNameAdvancedEngine.saveRecoveryDraft(
                context,
                CodeToNameRecoveryDraft(
                    inputJson = text,
                    fileName = importedFileName,
                    mappingSource = selectedMappingSource,
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    // Debounced converted flag search + entry filter off-Main with automatic pagination reset
    LaunchedEffect(searchConvertedQuery, entryFilter, conversionResult) {
        val all = conversionResult?.convertedFlags.orEmpty()
        if (searchConvertedQuery.isBlank() && entryFilter == ConvertedEntryFilter.ALL) {
            filteredConvertedFlags = all
            convertedVisibleLimit = 60
            return@LaunchedEffect
        }
        if (searchConvertedQuery.isNotBlank()) delay(220L)
        val q = searchConvertedQuery.trim().lowercase(Locale.ROOT)
        filteredConvertedFlags = withContext(Dispatchers.Default) {
            ensureActive()
            all.filter { uFlag ->
                val matchesFilter = when (entryFilter) {
                    ConvertedEntryFilter.ALL -> true
                    ConvertedEntryFilter.CONVERTED -> uFlag.isChanged
                    ConvertedEntryFilter.UNMAPPED -> !uFlag.isMapped || uFlag.unmappedSubFlags > 0
                    ConvertedEntryFilter.UNCHANGED -> !uFlag.isChanged
                }
                if (!matchesFilter) return@filter false
                if (q.isEmpty()) return@filter true
                uFlag.formattedKey.lowercase(Locale.ROOT).contains(q) ||
                    uFlag.originalKey.lowercase(Locale.ROOT).contains(q) ||
                    uFlag.numericCode.contains(q) ||
                    uFlag.subFlags.any {
                        it.formattedOutputString.lowercase(Locale.ROOT).contains(q) ||
                            it.originalEntryString.lowercase(Locale.ROOT).contains(q) ||
                            it.numericCode.contains(q)
                    }
            }
        }
        convertedVisibleLimit = 60
    }

    fun copyTextSafely(label: String, text: String, successToast: String) {
        coroutineScope.launch {
            val res = withContext(Dispatchers.IO) {
                SafeClipboardHelper.copyToClipboard(context, label, text)
            }
            when (res) {
                is ClipboardWriteResult.Success ->
                    Toast.makeText(context, successToast, Toast.LENGTH_SHORT).show()
                is ClipboardWriteResult.TooLarge -> {
                    validationNotice = res.message
                    Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                }
                is ClipboardWriteResult.Error ->
                    Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun pasteFromClipboardSafely() {
        coroutineScope.launch {
            val readRes = withContext(Dispatchers.IO) {
                SafeClipboardHelper.readClipboardText(context)
            }
            when (readRes) {
                is ClipboardReadResult.Success -> {
                    inputJsonText = readRes.text
                    importedFileName = "clipboard_input.json"
                    validationReport = null
                    validationNotice = "Pasted ${MetaToolsSharedUtils.formatBytes(readRes.byteSize.toLong())} from clipboard" +
                        if (readRes.text.length > 24_000) " (preview capped for speed; full payload retained)" else ""
                }
                is ClipboardReadResult.Empty -> {
                    Toast.makeText(context, "Clipboard is empty", Toast.LENGTH_SHORT).show()
                }
                is ClipboardReadResult.NonText -> {
                    val mimeDesc = readRes.mimeTypes.take(2).joinToString(", ").ifEmpty { "binary" }
                    val msg = "Clipboard holds non-text data ($mimeDesc). Copy JSON text first."
                    validationNotice = "Invalid clipboard paste: $msg"
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
                is ClipboardReadResult.TooLarge -> {
                    validationNotice = "Warning: ${readRes.message}"
                    Toast.makeText(context, readRes.message, Toast.LENGTH_LONG).show()
                }
                is ClipboardReadResult.Error -> {
                    validationNotice = "Warning: ${readRes.message}"
                    Toast.makeText(context, readRes.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun cancelActiveJob() {
        activeJob?.cancel(CancellationException("User cancelled"))
        activeJob = null
        isConverting = false
        operationProgress?.jobId?.let { PerformanceDiagnosticsManager.cancelJob(it) }
        operationProgress = OperationProgressState(
            isActive = false,
            stage = ProcessingStage.CANCELLED,
            toolId = "code_to_name",
            detail = "Conversion cancelled",
            isCancelled = true
        )
    }

    // SAF Import Launcher (Single)
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                val jobId = PerformanceDiagnosticsManager.startJob(
                    toolId = "code_to_name",
                    title = "Import JSON File",
                    stage = ProcessingStage.READING_FILE
                )
                operationProgress = OperationProgressState(
                    isActive = true,
                    stage = ProcessingStage.READING_FILE,
                    toolId = "code_to_name",
                    detail = "Reading selected JSON...",
                    jobId = jobId
                )
                try {
                    val (desc, content) = withContext(Dispatchers.IO) {
                        StreamingJsonIo.readUriTextStreaming(context, uri, "code_to_name")
                    }
                    inputJsonText = content
                    importedFileName = desc.displayName
                    validationNotice = "Imported ${desc.displayName} (${MetaToolsSharedUtils.formatBytes(desc.byteSize)})"
                    withContext(Dispatchers.IO) {
                        MetaToolsSharedUtils.recordRecentFile(
                            context,
                            RecentFileEntry(
                                toolId = "code_to_name",
                                fileName = desc.displayName,
                                uriString = uri.toString(),
                                summary = MetaToolsSharedUtils.formatBytes(desc.byteSize)
                            )
                        )
                    }
                    refreshRecentActivity()
                    PerformanceDiagnosticsManager.finishJob(jobId, success = true)
                    operationProgress = null
                    Toast.makeText(context, "Loaded ${desc.displayName}", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    PerformanceDiagnosticsManager.finishJob(jobId, success = false)
                    operationProgress = OperationProgressState(
                        isActive = false,
                        stage = ProcessingStage.FAILED,
                        toolId = "code_to_name",
                        errorMessage = e.message
                    )
                    Toast.makeText(context, "Error importing: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // SAF Multi-Import Launcher (Batch)
    val batchImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            coroutineScope.launch {
                val added = withContext(Dispatchers.IO) {
                    uris.mapNotNull { uri ->
                        runCatching {
                            val (desc, raw) = StreamingJsonIo.readUriTextStreaming(context, uri, "code_to_name")
                            BatchConversionItem(
                                fileName = desc.displayName,
                                rawContent = raw,
                                byteSize = desc.byteSize
                            )
                        }.getOrNull()
                    }
                }
                batchQueue = batchQueue + added
                Toast.makeText(context, "Added ${added.size} file(s) to batch queue", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // SAF Export Launcher (Single — streaming JsonWriter directly to Uri)
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        val res = conversionResult
        if (uri != null && res != null) {
            coroutineScope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        StreamingJsonIo.writeToUriStreaming(context, uri, "code_to_name") { sink ->
                            JsonCodeToNameEngine.writeConvertedResultToSink(sink, res, formatStyle, indentOption)
                        }
                        MetaToolsSharedUtils.recordOperation(
                            context,
                            RecentOperationEntry("code_to_name", "Exported $importedFileName", "${formatStyle.name} JSON (${indentOption.label}, ${res.stats.totalUniversalFlags} flags)")
                        )
                    }
                    refreshRecentActivity()
                    Toast.makeText(context, "Exported JSON saved successfully!", Toast.LENGTH_LONG).show()
                    showExportDialog = false
                } catch (e: Exception) {
                    Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // SAF Export Launcher (Batch item)
    val batchExportSingleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        val item = pendingBatchExportItem
        val res = item?.result?.baseResult
        if (uri != null && res != null) {
            coroutineScope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        StreamingJsonIo.writeToUriStreaming(context, uri, "code_to_name") { sink ->
                            JsonCodeToNameEngine.writeConvertedResultToSink(sink, res, formatStyle, indentOption)
                        }
                    }
                    Toast.makeText(context, "Saved ${item.fileName}", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "Save failed: ${e.message}", Toast.LENGTH_LONG).show()
                } finally {
                    pendingBatchExportItem = null
                }
            }
        }
    }

    // SAF Export Launcher (Quick Report / Collisions / Overrides)
    val quickReportExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null && quickExportContent.isNotEmpty()) {
            coroutineScope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        StreamingJsonIo.writeTextToUriStreaming(context, uri, quickExportContent, "code_to_name")
                    }
                    Toast.makeText(context, "Report saved to storage", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "Save failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun executeConversion(
        overrideOptions: CodeToNameConversionOptions = conversionOptions,
        overrideDirection: ConversionDirection = conversionDirection,
        overrideIndent: JsonIndentOption = indentOption
    ) {
        if (inputJsonText.isBlank()) {
            validationNotice = "Invalid JSON: Please import or paste JSON first"
            Toast.makeText(context, "Please import or paste JSON first", Toast.LENGTH_SHORT).show()
            return
        }

        val effectiveOptions = overrideOptions.copy(
            direction = overrideDirection,
            indentOption = overrideIndent
        )

        activeJob?.cancel(CancellationException("Restarted conversion"))
        val jobId = PerformanceDiagnosticsManager.startJob(
            toolId = "code_to_name",
            title = "Convert $importedFileName (${overrideDirection.label})",
            stage = ProcessingStage.BUILDING_INDEX
        )
        val launched = coroutineScope.launch {
            isConverting = true
            entryProgressProcessed = 0
            entryProgressTotal = 0
            operationProgress = OperationProgressState(
                isActive = true,
                stage = ProcessingStage.BUILDING_INDEX,
                toolId = "code_to_name",
                detail = "Validating JSON syntax...",
                jobId = jobId
            )
            try {
                // Pre-validate JSON syntax with exact line/column before modifying/clearing anything
                val syntaxCheck = withContext(Dispatchers.Default) {
                    ensureActive()
                    MetaToolsSharedUtils.validateJsonWithLocation(inputJsonText)
                }
                if (!syntaxCheck.isValid) {
                    validationReport = syntaxCheck
                    val errMsg = syntaxCheck.formattedMessage()
                    validationNotice = errMsg
                    PerformanceDiagnosticsManager.finishJob(jobId, success = false)
                    operationProgress = OperationProgressState(
                        isActive = false,
                        stage = ProcessingStage.FAILED,
                        toolId = "code_to_name",
                        errorMessage = errMsg,
                        canRetry = false
                    )
                    Toast.makeText(context, errMsg, Toast.LENGTH_LONG).show()
                    return@launch
                }
                validationReport = syntaxCheck

                val useCustom = selectedMappingSource == CodeToNameMappingSource.CUSTOM && viewModel.hasCustomMapping.value
                val biIdx = builtInIndex ?: viewModel.getMappingIndexByType(useCustom = false).also {
                    builtInIndex = it
                    builtInFlags = it.flags
                }
                val cuIdx = if (useCustom) {
                    customIndex ?: viewModel.getMappingIndexByType(useCustom = true).also {
                        customIndex = it
                        customFlags = it.flags
                    }
                } else null
                val activeIdx = when (selectedMappingSource) {
                    CodeToNameMappingSource.IMPORTED_LOCAL -> localImportedIndex?.takeIf { it.flags.isNotEmpty() } ?: biIdx
                    CodeToNameMappingSource.CUSTOM -> cuIdx?.takeIf { it.flags.isNotEmpty() } ?: biIdx
                    CodeToNameMappingSource.BUILT_IN -> biIdx
                }

                PerformanceDiagnosticsManager.updateJobStage(jobId, ProcessingStage.RESOLVING_NAMES)
                operationProgress = operationProgress?.copy(
                    stage = ProcessingStage.RESOLVING_NAMES,
                    detail = if (overrideDirection == ConversionDirection.CODE_TO_NAME) {
                        "Mapping numeric codes to names..."
                    } else {
                        "Reversing names back to numeric codes..."
                    }
                )

                val result = withContext(Dispatchers.Default) {
                    ensureActive()
                    CodeToNameAdvancedEngine.convertAdvanced(
                        inputJson = inputJsonText,
                        mappingFlags = activeIdx.flags,
                        manualCorrections = manualCorrections,
                        options = effectiveOptions,
                        onEntryProgress = { proc, tot ->
                            entryProgressProcessed = proc
                            entryProgressTotal = tot
                        },
                        mappingIndex = activeIdx,
                        preferredStyle = formatStyle
                    )
                }

                if (result.isSuccess) {
                    val adv = result.getOrThrow()
                    val res = adv.baseResult
                    advancedResult = adv
                    conversionResult = res
                    viewTab = ConverterViewTab.CONVERTED_JSON
                    validationNotice = "Converted (${overrideDirection.label}) • ${res.stats.mappedUniversalFlags}/${res.stats.totalUniversalFlags} universal mapped"

                    withContext(Dispatchers.IO) {
                        val mappingSourceLabel = when (selectedMappingSource) {
                            CodeToNameMappingSource.BUILT_IN -> "Askxtylishh.json"
                            CodeToNameMappingSource.CUSTOM -> "Custom Mapping"
                            CodeToNameMappingSource.IMPORTED_LOCAL -> localImportedFileName ?: "Imported Local Mapping"
                        }
                        saveConversionHistory(
                            prefs = prefs,
                            fileName = importedFileName,
                            mapping = mappingSourceLabel,
                            stats = res.stats
                        )
                        MetaToolsSharedUtils.recordOperation(
                            context,
                            RecentOperationEntry(
                                toolId = "code_to_name",
                                title = "Converted (${overrideDirection.label}) $importedFileName",
                                detail = "${res.stats.mappedUniversalFlags}/${res.stats.totalUniversalFlags} universal • ${String.format(Locale.US, "%.1f", res.stats.mappingCoveragePercentage)}%",
                                success = true
                            )
                        )
                    }
                    refreshRecentActivity()
                    PerformanceDiagnosticsManager.finishJob(jobId, success = true)
                    operationProgress = null

                    Toast.makeText(
                        context,
                        "Converted! ${res.stats.mappedUniversalFlags}/${res.stats.totalUniversalFlags} flags (${String.format(Locale.US, "%.1f", res.stats.mappingCoveragePercentage)}% mapped)",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    val msg = result.exceptionOrNull()?.message ?: "Conversion failed"
                    validationNotice = "Invalid: $msg"
                    PerformanceDiagnosticsManager.finishJob(jobId, success = false)
                    operationProgress = OperationProgressState(
                        isActive = false,
                        stage = ProcessingStage.FAILED,
                        toolId = "code_to_name",
                        errorMessage = msg,
                        canRetry = true
                    )
                    withContext(Dispatchers.IO) {
                        MetaToolsSharedUtils.recordOperation(
                            context,
                            RecentOperationEntry("code_to_name", "Conversion Failed: $importedFileName", msg, success = false)
                        )
                    }
                    refreshRecentActivity()
                    Toast.makeText(context, "Conversion failed: $msg", Toast.LENGTH_LONG).show()
                }
            } catch (_: CancellationException) {
                PerformanceDiagnosticsManager.finishJob(jobId, success = false, cancelled = true)
            } catch (e: Exception) {
                PerformanceDiagnosticsManager.recordFailure("code_to_name", ProcessingStage.RESOLVING_NAMES, e)
                PerformanceDiagnosticsManager.finishJob(jobId, success = false)
                operationProgress = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.FAILED,
                    toolId = "code_to_name",
                    errorMessage = e.message,
                    canRetry = true
                )
                Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                isConverting = false
            }
        }
        PerformanceDiagnosticsManager.attachJobHandle(jobId, launched)
        activeJob = launched
    }

    fun executeBatchConversion(retryFailedOnly: Boolean) {
        if (batchQueue.isEmpty() || isBatchRunning) return
        coroutineScope.launch {
            batchSignal.reset()
            isBatchRunning = true
            try {
                val useCustom = selectedMappingSource == CodeToNameMappingSource.CUSTOM && viewModel.hasCustomMapping.value
                val activeIdx = if (selectedMappingSource == CodeToNameMappingSource.IMPORTED_LOCAL && localImportedIndex != null) {
                    localImportedIndex!!
                } else {
                    viewModel.getMappingIndexByType(useCustom = useCustom)
                }
                val effectiveOpts = conversionOptions.copy(
                    direction = conversionDirection,
                    indentOption = indentOption
                )
                val indices = batchQueue.indices.filter { idx ->
                    val st = batchQueue[idx].status
                    if (retryFailedOnly) (st == BatchItemStatus.FAILED || st == BatchItemStatus.CANCELLED) else true
                }
                for (idx in indices) {
                    if (batchSignal.isCancelled.value) {
                        batchQueue = batchQueue.mapIndexed { i, item ->
                            if (i >= idx && item.status == BatchItemStatus.QUEUED) item.copy(status = BatchItemStatus.CANCELLED) else item
                        }
                        break
                    }
                    batchSignal.awaitIfPaused()
                    if (batchSignal.isCancelled.value) break

                    val current = batchQueue[idx]
                    batchQueue = batchQueue.toMutableList().also { list ->
                        list[idx] = current.copy(status = BatchItemStatus.RUNNING, errorMessage = null)
                    }

                    val convResult = withContext(Dispatchers.Default) {
                        ensureActive()
                        CodeToNameAdvancedEngine.convertAdvanced(
                            inputJson = current.rawContent,
                            mappingFlags = activeIdx.flags,
                            manualCorrections = manualCorrections,
                            options = effectiveOpts,
                            mappingIndex = activeIdx,
                            preferredStyle = formatStyle
                        )
                    }
                    batchQueue = batchQueue.toMutableList().also { list ->
                        list[idx] = if (convResult.isSuccess) {
                            val adv = convResult.getOrThrow()
                            current.copy(
                                status = BatchItemStatus.COMPLETED,
                                processedEntries = adv.baseResult.stats.totalUniversalFlags,
                                totalEntries = adv.baseResult.stats.totalUniversalFlags,
                                result = adv
                            )
                        } else {
                            current.copy(
                                status = BatchItemStatus.FAILED,
                                errorMessage = convResult.exceptionOrNull()?.message ?: "Invalid JSON"
                            )
                        }
                    }
                }
                val done = batchQueue.count { it.status == BatchItemStatus.COMPLETED }
                withContext(Dispatchers.IO) {
                    MetaToolsSharedUtils.recordOperation(
                        context,
                        RecentOperationEntry("code_to_name", "Batch Conversion", "$done/${batchQueue.size} files succeeded")
                    )
                }
                refreshRecentActivity()
            } finally {
                isBatchRunning = false
            }
        }
    }

    val theme = LocalMetaTheme.current
    val hasPhoto = !theme.activePhoto.internalFilePath.isNullOrBlank()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (hasPhoto) Color.Transparent else theme.background)
    ) {
        // Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = theme.screenHorizontalPadding, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("button_code_to_name_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to Tools",
                    tint = theme.textPrimary
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "JSON Code to Name Converter",
                    color = theme.textPrimary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(17f),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Convert numeric codes to readable flag names",
                    color = theme.textSecondary,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(11.5f)
                )
            }

            // Quick History & Lookup icons
            IconButton(
                onClick = { showLookupDialog = true },
                modifier = Modifier.testTag("button_code_lookup")
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Code Lookup",
                    tint = theme.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = { showHistoryDialog = true },
                modifier = Modifier.testTag("button_conversion_history")
            ) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = "History",
                    tint = theme.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        ToolSubTabStrip(
            tabs = listOf(
                ToolSubTabItem(CodeToNameSubTab.SINGLE, "Single Convert", testTag = "c2n_subtab_single"),
                ToolSubTabItem(
                    CodeToNameSubTab.BATCH,
                    "Batch Queue",
                    badge = if (batchQueue.isNotEmpty()) "${batchQueue.size}" else null,
                    testTag = "c2n_subtab_batch"
                ),
                ToolSubTabItem(
                    CodeToNameSubTab.OVERRIDES_DIFF,
                    "Overrides & Diff",
                    badge = if (manualCorrections.isNotEmpty()) "${manualCorrections.size}" else null,
                    accent = theme.infoColor,
                    testTag = "c2n_subtab_overrides"
                ),
                ToolSubTabItem(
                    CodeToNameSubTab.RECENT,
                    "Recent",
                    badge = if (recentOps.isNotEmpty()) "${recentOps.size}" else null,
                    testTag = "c2n_subtab_recent"
                )
            ),
            selectedTab = activeSubTab,
            onSelectTab = { activeSubTab = it },
            modifier = Modifier.padding(horizontal = theme.screenHorizontalPadding, vertical = 4.dp)
        )

        Spacer(modifier = Modifier.height(6.dp))

        operationProgress?.let { progress ->
            OperationProgressBanner(
                state = progress,
                onCancel = { cancelActiveJob() },
                onDismiss = { operationProgress = null },
                onRetry = if (progress.canRetry) { { executeConversion() } } else null,
                modifier = Modifier.padding(horizontal = theme.screenHorizontalPadding, vertical = 4.dp),
                testTag = "c2n_operation_progress_banner"
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = theme.screenHorizontalPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (activeSubTab == CodeToNameSubTab.SINGLE) {
                if (recoveryDraft != null && !draftBannerDismissed && inputJsonText.isBlank()) {
                    item {
                        ValidationNoticeBanner(
                            title = "Recoverable Input Draft Available",
                            message = "${recoveryDraft!!.fileName} • ${recoveryDraft!!.inputJson.length} chars",
                            tone = BannerTone.INFO,
                            actionLabel = "Restore Previous Session Draft",
                            onAction = {
                                inputJsonText = recoveryDraft!!.inputJson
                                importedFileName = recoveryDraft!!.fileName
                                selectedMappingSource = recoveryDraft!!.mappingSource
                                draftBannerDismissed = true
                            },
                            onDismiss = { draftBannerDismissed = true },
                            testTag = "c2n_draft_recovery_banner"
                        )
                    }
                }

                // Section 1: Mapping Database Selector & Stats Card
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
                        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
                        shape = RoundedCornerShape(theme.cardRadius)
                    ) {
                        Column(
                            modifier = Modifier.padding(theme.cardPadding),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "MAPPING DATABASE SOURCE",
                                    color = theme.textTertiary,
                                    fontFamily = theme.fontCategoryHeader,
                                    fontSize = theme.scaledSp(11f),
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp
                                )

                                Text(
                                    text = when (selectedMappingSource) {
                                        CodeToNameMappingSource.IMPORTED_LOCAL -> {
                                            if (localImportedFlags.isNotEmpty()) {
                                                "${localImportedFileName ?: "Local"} (${localImportedFlags.size} flags)"
                                            } else {
                                                "Askxtylishh (${builtInFlags.size} flags)"
                                            }
                                        }
                                        CodeToNameMappingSource.CUSTOM -> {
                                            if (customFlags.isNotEmpty()) "Custom (${customFlags.size} flags)"
                                            else "Askxtylishh (${builtInFlags.size} flags)"
                                        }
                                        CodeToNameMappingSource.BUILT_IN -> "Askxtylishh (${builtInFlags.size} flags)"
                                    },
                                    color = theme.accent,
                                    fontFamily = theme.fontBody,
                                    fontSize = theme.scaledSp(11.5f),
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = selectedMappingSource == CodeToNameMappingSource.BUILT_IN,
                                        onClick = {
                                            selectedMappingSource = CodeToNameMappingSource.BUILT_IN
                                            if (conversionResult != null) executeConversion()
                                        },
                                        label = { Text("Built-in (Askxtylishh.json)", fontFamily = theme.fontButton, fontSize = theme.scaledSp(12f)) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = theme.cardHover,
                                            labelColor = theme.textSecondary,
                                            selectedContainerColor = theme.accentContainer,
                                            selectedLabelColor = theme.accent
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = selectedMappingSource == CodeToNameMappingSource.BUILT_IN,
                                            borderColor = theme.border,
                                            selectedBorderColor = theme.accent
                                        ),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.weight(1f)
                                    )

                                    FilterChip(
                                        selected = selectedMappingSource == CodeToNameMappingSource.CUSTOM,
                                        onClick = {
                                            if (!hasCustomMapping || customFlags.isEmpty()) {
                                                Toast.makeText(context, "Import a custom mapping in Settings first", Toast.LENGTH_SHORT).show()
                                            } else {
                                                selectedMappingSource = CodeToNameMappingSource.CUSTOM
                                                if (conversionResult != null) executeConversion()
                                            }
                                        },
                                        label = { Text("Custom Mapping", fontFamily = theme.fontButton, fontSize = theme.scaledSp(12f)) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = theme.cardHover,
                                            labelColor = theme.textSecondary,
                                            selectedContainerColor = theme.accentContainer,
                                            selectedLabelColor = theme.accent
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = selectedMappingSource == CodeToNameMappingSource.CUSTOM,
                                            borderColor = theme.border,
                                            selectedBorderColor = theme.accent
                                        ),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                FilterChip(
                                    selected = selectedMappingSource == CodeToNameMappingSource.IMPORTED_LOCAL,
                                    onClick = {
                                        localMappingPickerLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                                    },
                                    label = {
                                        val txt = if (localImportedFileName != null && localImportedFlags.isNotEmpty()) {
                                            "Import Your Mapping · ${localImportedFileName} (${localImportedFlags.size})"
                                        } else {
                                            "Import Your Mapping"
                                        }
                                        Text(txt, fontFamily = theme.fontButton, fontSize = theme.scaledSp(12f))
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = theme.cardHover,
                                        labelColor = theme.textSecondary,
                                        selectedContainerColor = theme.accentContainer,
                                        selectedLabelColor = theme.accent
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selectedMappingSource == CodeToNameMappingSource.IMPORTED_LOCAL,
                                        borderColor = theme.border,
                                        selectedBorderColor = theme.accent
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("chip_import_your_mapping_local")
                                )
                            }

                            HorizontalDivider(color = theme.divider)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "DIRECTION",
                                    color = theme.textTertiary,
                                    fontFamily = theme.fontCategoryHeader,
                                    fontSize = theme.scaledSp(10.5f),
                                    fontWeight = FontWeight.Bold
                                )
                                ConversionDirection.entries.forEach { dir ->
                                    val selected = conversionDirection == dir
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            conversionDirection = dir
                                            if (inputJsonText.isNotBlank() && conversionResult != null) {
                                                executeConversion(overrideDirection = dir)
                                            }
                                        },
                                        label = { Text(dir.label, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.SemiBold) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = theme.cardHover,
                                            labelColor = theme.textSecondary,
                                            selectedContainerColor = theme.infoContainer,
                                            selectedLabelColor = theme.infoColor
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = selected,
                                            borderColor = theme.border,
                                            selectedBorderColor = theme.infoColor
                                        ),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.weight(1f).testTag("c2n_dir_${dir.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }

                // Section 2: Input Controls Card
                item {
                    val isLargeInputMode = inputJsonText.length > 24_000
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
                        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
                        shape = RoundedCornerShape(theme.cardRadius)
                    ) {
                        Column(
                            modifier = Modifier.padding(theme.cardPadding),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (conversionDirection == ConversionDirection.CODE_TO_NAME) {
                                        "CODE-BASED INPUT JSON"
                                    } else {
                                        "NAME-BASED INPUT JSON"
                                    },
                                    color = theme.textTertiary,
                                    fontFamily = theme.fontCategoryHeader,
                                    fontSize = theme.scaledSp(11f),
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    TextButton(
                                        onClick = {
                                            importLauncher.launch(arrayOf("application/json", "*/*"))
                                        },
                                        modifier = Modifier.height(30.dp)
                                    ) {
                                        Icon(Icons.Default.FileUpload, contentDescription = null, tint = theme.accent, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text("Import", color = theme.accent, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                                    }

                                    TextButton(
                                        onClick = { pasteFromClipboardSafely() },
                                        modifier = Modifier.height(30.dp).testTag("c2n_button_paste")
                                    ) {
                                        Icon(Icons.Default.ContentPaste, contentDescription = null, tint = theme.infoColor, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text("Paste", color = theme.infoColor, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                                    }

                                    TextButton(
                                        onClick = {
                                            inputJsonText = JsonCodeToNameEngine.EXAMPLE_INPUT
                                            importedFileName = "example_backup.json"
                                            validationReport = null
                                            validationNotice = "Loaded example JSON"
                                        },
                                        modifier = Modifier.height(30.dp)
                                    ) {
                                        Text("Example", color = theme.textTertiary, fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                                    }
                                }
                            }

                            if (isLargeInputMode) {
                                val boundedInputPreview = remember(inputJsonText, theme) {
                                    highlightJsonTokens(inputJsonText.take(24_000), theme = theme)
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(theme.inputBackground)
                                        .border(1.dp, theme.infoColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Large Input Mode (${MetaToolsSharedUtils.formatBytes(inputJsonText.length.toLong())}) — Full file active",
                                            color = theme.infoColor,
                                            fontFamily = theme.fontBody,
                                            fontSize = theme.scaledSp(11f),
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${inputJsonText.length} chars",
                                            color = theme.textTertiary,
                                            fontFamily = theme.fontBody,
                                            fontSize = theme.scaledSp(10f)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(120.dp)
                                            .verticalScroll(rememberScrollState())
                                    ) {
                                        Text(
                                            text = boundedInputPreview,
                                            fontSize = theme.scaledSp(11f),
                                            fontFamily = theme.fontFlagCode
                                        )
                                    }
                                }
                            } else {
                                OutlinedTextField(
                                    value = inputJsonText,
                                    onValueChange = {
                                        inputJsonText = it
                                        validationReport = null
                                        validationNotice = null
                                    },
                                    placeholder = {
                                        Text(
                                            text = if (conversionDirection == ConversionDirection.CODE_TO_NAME) {
                                                "{\n  \"69718:\": [\"4: : true\", \"1: : true\"],\n  \"53982:\": [\"0: : true\"],\n  \"_qe_overrides_\": []\n}"
                                            } else {
                                                "{\n  \"130058:ig_loot_android\": [\"0: is_enabled: true\"],\n  \"_qe_overrides_\": []\n}"
                                            },
                                            color = theme.textTertiary,
                                            fontSize = theme.scaledSp(11.5f),
                                            fontFamily = theme.fontFlagCode
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                        .testTag("input_code_json"),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = theme.inputBackground,
                                        unfocusedContainerColor = theme.inputBackground,
                                        focusedBorderColor = if (validationReport?.isValid == false) theme.errorColor else theme.accent,
                                        unfocusedBorderColor = if (validationReport?.isValid == false) theme.errorColor else theme.border,
                                        focusedTextColor = theme.textPrimary,
                                        unfocusedTextColor = theme.textPrimary
                                    ),
                                    shape = RoundedCornerShape(theme.searchRadius)
                                )
                            }

                            // Format / Minify + Indent (2sp / 4sp) toolbar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        if (inputJsonText.isBlank()) return@OutlinedButton
                                        coroutineScope.launch {
                                            val formatted = withContext(Dispatchers.Default) {
                                                JsonCodeToNameEngine.reformatJson(inputJsonText, pretty = true, indentOption = indentOption)
                                            }
                                            if (formatted.isSuccess) {
                                                inputJsonText = formatted.getOrThrow()
                                                validationReport = MetaToolsSharedUtils.JsonValidationReport(isValid = true)
                                                validationNotice = "Formatted JSON (${indentOption.label})"
                                            } else {
                                                val err = formatted.exceptionOrNull()?.message ?: "Malformed JSON"
                                                validationNotice = err
                                                Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(theme.buttonRadius),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.textPrimary),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, theme.border),
                                    modifier = Modifier.height(34.dp).testTag("c2n_button_format_json")
                                ) {
                                    Text("Format JSON", fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                                }

                                OutlinedButton(
                                    onClick = {
                                        if (inputJsonText.isBlank()) return@OutlinedButton
                                        coroutineScope.launch {
                                            val minified = withContext(Dispatchers.Default) {
                                                JsonCodeToNameEngine.reformatJson(inputJsonText, pretty = false, indentOption = indentOption)
                                            }
                                            if (minified.isSuccess) {
                                                inputJsonText = minified.getOrThrow()
                                                validationReport = MetaToolsSharedUtils.JsonValidationReport(isValid = true)
                                                validationNotice = "Minified JSON"
                                            } else {
                                                val err = minified.exceptionOrNull()?.message ?: "Malformed JSON"
                                                validationNotice = err
                                                Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(theme.buttonRadius),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.textPrimary),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, theme.border),
                                    modifier = Modifier.height(34.dp).testTag("c2n_button_minify_json")
                                ) {
                                    Text("Minify JSON", fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f))
                                }

                                JsonIndentOption.entries.forEach { opt ->
                                    val selected = indentOption == opt
                                    FilterChip(
                                        selected = selected,
                                        onClick = { indentOption = opt },
                                        label = { Text("${opt.spaces}sp Indent", fontFamily = theme.fontButton, fontSize = theme.scaledSp(10.5f)) },
                                        shape = RoundedCornerShape(8.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = theme.cardHover,
                                            labelColor = theme.textSecondary,
                                            selectedContainerColor = theme.accentContainer,
                                            selectedLabelColor = theme.accent
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = selected,
                                            borderColor = theme.border,
                                            selectedBorderColor = theme.accent
                                        ),
                                        modifier = Modifier.height(30.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        coroutineScope.launch {
                                            val report = withContext(Dispatchers.Default) {
                                                MetaToolsSharedUtils.validateJsonWithLocation(inputJsonText)
                                            }
                                            validationReport = report
                                            val msg = if (report.isValid && report.duplicateKeys.isNotEmpty()) {
                                                "${report.formattedMessage()} • ${report.duplicateKeys.size} duplicate key(s)"
                                            } else {
                                                report.formattedMessage()
                                            }
                                            validationNotice = msg
                                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    shape = RoundedCornerShape(theme.buttonRadius),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.textSecondary),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, theme.border),
                                    modifier = Modifier.weight(1f).testTag("c2n_button_validate")
                                ) {
                                    Text("Validate", fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                                }

                                if (inputJsonText.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = {
                                            inputJsonText = ""
                                            conversionResult = null
                                            advancedResult = null
                                            validationReport = null
                                            validationNotice = null
                                        },
                                        shape = RoundedCornerShape(theme.buttonRadius),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.textSecondary),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, theme.border),
                                        modifier = Modifier.weight(0.8f)
                                    ) {
                                        Text("Clear", fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                                    }
                                }

                                Button(
                                    onClick = { executeConversion() },
                                    modifier = Modifier
                                        .weight(1.4f)
                                        .testTag("button_execute_convert"),
                                    colors = theme.primaryButtonColors(),
                                    shape = RoundedCornerShape(theme.buttonRadius)
                                ) {
                                    if (isConverting) {
                                        CircularProgressIndicator(color = theme.onAccent, modifier = Modifier.size(16.dp))
                                    } else {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Convert", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(12.5f))
                                    }
                                }
                            }

                            if (isConverting && entryProgressTotal > 0) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "Processing entries: $entryProgressProcessed / $entryProgressTotal",
                                        color = theme.textSecondary,
                                        fontFamily = theme.fontBody,
                                        fontSize = theme.scaledSp(11f)
                                    )
                                    LinearProgressIndicator(
                                        progress = { (entryProgressProcessed.toFloat() / entryProgressTotal.toFloat()).coerceIn(0f, 1f) },
                                        color = theme.progressActive,
                                        trackColor = theme.progressTrack,
                                        modifier = Modifier.fillMaxWidth().height(4.dp)
                                    )
                                }
                            }

                            if (validationNotice != null) {
                                val isErrorNotice = validationNotice!!.startsWith("Invalid") ||
                                    validationNotice!!.startsWith("Warning") ||
                                    validationReport?.isValid == false
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isErrorNotice) theme.errorContainer else theme.accentContainer)
                                        .border(1.dp, if (isErrorNotice) theme.errorColor.copy(alpha = 0.45f) else theme.accentBorder, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 10.dp, vertical = 7.dp)
                                        .testTag("c2n_validation_notice")
                                ) {
                                    Text(
                                        text = validationNotice!!,
                                        color = if (isErrorNotice) theme.errorContent else theme.accent,
                                        fontFamily = theme.fontBody,
                                        fontSize = theme.scaledSp(11f),
                                        fontWeight = if (isErrorNotice) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (showAdvancedOptions) "Hide Filter & Preservation Options" else "Show Filter & Preservation Options",
                                    color = theme.infoColor,
                                    fontFamily = theme.fontButton,
                                    fontSize = theme.scaledSp(11.5f),
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clickable { showAdvancedOptions = !showAdvancedOptions }
                                        .testTag("c2n_toggle_options")
                                )
                                if (conversionOptions.excludeCategories.isNotEmpty() ||
                                    conversionOptions.selectedUniversalCodes != null ||
                                    conversionOptions.excludedSubFlagKeys.isNotEmpty()
                                ) {
                                    Text(
                                        text = "Reset Selections",
                                        color = theme.warningColor,
                                        fontFamily = theme.fontButton,
                                        fontSize = theme.scaledSp(11f),
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable {
                                            val reset = CodeToNameConversionOptions(
                                                useManualCorrections = conversionOptions.useManualCorrections,
                                                preserveUnknownProperties = conversionOptions.preserveUnknownProperties,
                                                preserveKeyOrder = conversionOptions.preserveKeyOrder
                                            )
                                            conversionOptions = reset
                                            if (inputJsonText.isNotBlank()) executeConversion(reset)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Live Smart Format & Source Match Card
                item {
                    CodeToNameFormatDetectionCard(
                        report = detectionReport,
                        currentSource = selectedMappingSource,
                        onApplyRecommendedSource = { recommended ->
                            if (recommended == CodeToNameMappingSource.CUSTOM && (!hasCustomMapping || customFlags.isEmpty())) {
                                Toast.makeText(context, "Custom mapping not configured", Toast.LENGTH_SHORT).show()
                            } else {
                                selectedMappingSource = recommended
                                if (conversionResult != null) executeConversion()
                            }
                        },
                        onRecoverBrokenJson = {
                            val recovered = CodeToNameAdvancedEngine.recoverPartialJsonEntries(inputJsonText)
                            if (recovered != "{}") {
                                inputJsonText = recovered
                                validationNotice = "Recovered valid entries from malformed JSON"
                            } else {
                                Toast.makeText(context, "No recoverable entries found", Toast.LENGTH_SHORT).show()
                            }
                        },
                        hasInput = inputJsonText.isNotBlank()
                    )
                }

                if (showAdvancedOptions) {
                    item {
                        val categories = remember(activeMappingFlags) {
                            activeMappingFlags.map { it.category }.distinct().sorted()
                        }
                        CodeToNameConversionOptionsCard(
                            options = conversionOptions,
                            availableCategories = categories,
                            onUpdateOptions = { next ->
                                conversionOptions = next
                            }
                        )
                    }
                }

                // Section 3: Analysis Dashboard (When conversionResult != null)
                if (conversionResult != null) {
                    val stats = conversionResult!!.stats

                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
                            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
                            shape = RoundedCornerShape(theme.cardRadius)
                        ) {
                            Column(
                                modifier = Modifier.padding(theme.cardPadding),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "CONVERSION ANALYSIS",
                                        color = theme.textTertiary,
                                        fontFamily = theme.fontCategoryHeader,
                                        fontSize = theme.scaledSp(11f),
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.5.sp
                                    )

                                    Text(
                                        text = "${String.format(Locale.US, "%.1f", stats.mappingCoveragePercentage)}% Mapped",
                                        color = if (stats.mappingCoveragePercentage >= 80f) theme.accent else theme.warningColor,
                                        fontFamily = theme.fontBody,
                                        fontSize = theme.scaledSp(12f),
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                LinearProgressIndicator(
                                    progress = { stats.mappingCoveragePercentage / 100f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = theme.progressActive,
                                    trackColor = theme.progressTrack
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    StatBox(label = "Universal", value = "${stats.totalUniversalFlags}", modifier = Modifier.weight(1f))
                                    StatBox(label = "Mapped U.", value = "${stats.mappedUniversalFlags}", color = theme.accent, modifier = Modifier.weight(1f))
                                    StatBox(label = "Sub-Flags", value = "${stats.totalSubFlags}", modifier = Modifier.weight(1f))
                                    StatBox(label = "Mapped S.", value = "${stats.mappedSubFlags}", color = theme.accent, modifier = Modifier.weight(1f))
                                    StatBox(
                                        label = "Unmapped",
                                        value = "${stats.unmappedUniversalCodes + stats.unmappedSubflagCodes}",
                                        color = if (stats.unmappedUniversalCodes + stats.unmappedSubflagCodes > 0) theme.errorColor else theme.textSecondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { showUnmappedReportDialog = true },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(theme.buttonRadius),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.textPrimary),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, theme.border)
                                    ) {
                                        Icon(Icons.Default.Warning, contentDescription = null, tint = theme.warningColor, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Unmapped (${conversionResult!!.unmappedItems.size})", fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            val reportText = JsonCodeToNameEngine.generateReportText(
                                                fileName = importedFileName,
                                                mappingSource = when (selectedMappingSource) {
                                                    CodeToNameMappingSource.BUILT_IN -> "Askxtylishh.json"
                                                    CodeToNameMappingSource.CUSTOM -> "Custom Mapping"
                                                    CodeToNameMappingSource.IMPORTED_LOCAL -> localImportedFileName ?: "Imported Local Mapping"
                                                },
                                                stats = stats,
                                                unmappedItems = conversionResult!!.unmappedItems
                                            )
                                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, reportText)
                                                putExtra(Intent.EXTRA_SUBJECT, "Conversion Report: $importedFileName")
                                            }
                                            context.startActivity(Intent.createChooser(sendIntent, "Share Conversion Report"))
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(theme.buttonRadius),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.textPrimary),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, theme.border)
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null, tint = theme.accent, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Share Report", fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                                    }
                                }
                            }
                        }
                    }

                    // Verification, Confidence Breakdown, Checksums & Collisions Card
                    if (advancedResult != null) {
                        item {
                            CodeToNameConfidenceAndVerificationCard(
                                advancedResult = advancedResult!!,
                                onExportCollisions = {
                                    quickExportTitle = "Mapping Code Collisions (${advancedResult!!.collisions.size})"
                                    quickExportContent = CodeToNameAdvancedEngine.generateCollisionReport(advancedResult!!.collisions, asJson = true)
                                    quickExportSuggestedFile = "mapping_collisions_report.json"
                                },
                                onCopyChecksums = {
                                    val sha = "Input SHA-256: ${advancedResult!!.inputChecksum}\nOutput SHA-256: ${advancedResult!!.outputChecksum}"
                                    copyTextSafely("Checksums", sha, "Copied SHA-256 checksums")
                                }
                            )
                        }
                    }

                    // Section 4: Converted Output Controls & Preview
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
                            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
                            shape = RoundedCornerShape(theme.cardRadius)
                        ) {
                            Column(
                                modifier = Modifier.padding(theme.cardPadding),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (conversionResult!!.direction == ConversionDirection.CODE_TO_NAME) {
                                            "NAME-BASED CONVERTED JSON"
                                        } else {
                                            "CODE-BASED CONVERTED JSON"
                                        },
                                        color = theme.accent,
                                        fontFamily = theme.fontCategoryHeader,
                                        fontSize = theme.scaledSp(11f),
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.5.sp
                                    )

                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        FilterChip(
                                            selected = formatStyle == JsonFormatStyle.PRETTY,
                                            onClick = { formatStyle = JsonFormatStyle.PRETTY },
                                            label = { Text("Pretty", fontFamily = theme.fontButton, fontSize = theme.scaledSp(10.5f)) },
                                            shape = RoundedCornerShape(6.dp),
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = theme.cardHover,
                                                labelColor = theme.textSecondary,
                                                selectedContainerColor = theme.accentContainer,
                                                selectedLabelColor = theme.accent
                                            ),
                                            border = FilterChipDefaults.filterChipBorder(
                                                enabled = true,
                                                selected = formatStyle == JsonFormatStyle.PRETTY,
                                                borderColor = theme.border,
                                                selectedBorderColor = theme.accent
                                            ),
                                            modifier = Modifier.height(26.dp)
                                        )
                                        FilterChip(
                                            selected = formatStyle == JsonFormatStyle.COMPACT,
                                            onClick = { formatStyle = JsonFormatStyle.COMPACT },
                                            label = { Text("Compact", fontFamily = theme.fontButton, fontSize = theme.scaledSp(10.5f)) },
                                            shape = RoundedCornerShape(6.dp),
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = theme.cardHover,
                                                labelColor = theme.textSecondary,
                                                selectedContainerColor = theme.accentContainer,
                                                selectedLabelColor = theme.accent
                                            ),
                                            border = FilterChipDefaults.filterChipBorder(
                                                enabled = true,
                                                selected = formatStyle == JsonFormatStyle.COMPACT,
                                                borderColor = theme.border,
                                                selectedBorderColor = theme.accent
                                            ),
                                            modifier = Modifier.height(26.dp)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(theme.inputBackground)
                                        .padding(2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    ViewModeTab(
                                        title = "Converted",
                                        selected = viewTab == ConverterViewTab.CONVERTED_JSON,
                                        onClick = { viewTab = ConverterViewTab.CONVERTED_JSON },
                                        modifier = Modifier.weight(1f)
                                    )
                                    ViewModeTab(
                                        title = "Side by Side",
                                        selected = viewTab == ConverterViewTab.SIDE_BY_SIDE,
                                        onClick = { viewTab = ConverterViewTab.SIDE_BY_SIDE },
                                        modifier = Modifier.weight(1f)
                                    )
                                    ViewModeTab(
                                        title = "Diff (${advancedResult?.diffItems?.size ?: 0})",
                                        selected = viewTab == ConverterViewTab.DIFF_VIEW,
                                        onClick = { viewTab = ConverterViewTab.DIFF_VIEW },
                                        modifier = Modifier.weight(1f)
                                    )
                                    ViewModeTab(
                                        title = "Original",
                                        selected = viewTab == ConverterViewTab.INPUT_JSON,
                                        onClick = { viewTab = ConverterViewTab.INPUT_JSON },
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                OutlinedTextField(
                                    value = previewSearchQuery,
                                    onValueChange = { previewSearchQuery = it },
                                    placeholder = { Text("Search inside preview output...", color = theme.textTertiary, fontFamily = theme.fontInput, fontSize = theme.scaledSp(11f)) },
                                    leadingIcon = {
                                        Icon(Icons.Default.Search, contentDescription = null, tint = theme.textSecondary, modifier = Modifier.size(15.dp))
                                    },
                                    trailingIcon = {
                                        if (previewSearchQuery.isNotEmpty()) {
                                            IconButton(onClick = { previewSearchQuery = "" }) {
                                                Icon(Icons.Default.Clear, contentDescription = null, tint = theme.textSecondary, modifier = Modifier.size(15.dp))
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().height(44.dp).testTag("c2n_preview_search"),
                                    shape = RoundedCornerShape(theme.searchRadius),
                                    colors = theme.outlinedFieldColors(theme.inputBackground)
                                )

                                val highlightedDisplay = remember(viewTab, formatStyle, indentOption, conversionResult, advancedResult, inputJsonText, previewSearchQuery, theme) {
                                    val fullText = when (viewTab) {
                                        ConverterViewTab.CONVERTED_JSON -> {
                                            JsonCodeToNameEngine.getFormattedOutput(conversionResult!!, formatStyle, indentOption)
                                        }
                                        ConverterViewTab.INPUT_JSON -> inputJsonText
                                        ConverterViewTab.SIDE_BY_SIDE -> {
                                            val afterSnippet = JsonCodeToNameEngine.getFormattedOutput(conversionResult!!, formatStyle, indentOption).take(12_000)
                                            "// BEFORE:\n" +
                                                inputJsonText.take(600) + (if (inputJsonText.length > 600) "\n... [truncated]" else "") +
                                                "\n\n// AFTER:\n" + afterSnippet
                                        }
                                        ConverterViewTab.DIFF_VIEW -> {
                                            val diffs = advancedResult?.diffItems.orEmpty()
                                            if (diffs.isEmpty()) "No replacements applied."
                                            else diffs.take(150).joinToString("\n") { d ->
                                                "[${d.scope} | ${d.category}] ${d.originalKeyOrEntry}  ==>  ${d.convertedKeyOrEntry}"
                                            } + if (diffs.size > 150) "\n... (${diffs.size - 150} more changes)" else ""
                                        }
                                    }
                                    val trimmedQuery = previewSearchQuery.trim()
                                    val filteredForPreview = if (trimmedQuery.isNotEmpty() && viewTab != ConverterViewTab.CONVERTED_JSON.takeIf { formatStyle == JsonFormatStyle.COMPACT }) {
                                        val matchingLines = fullText.lineSequence()
                                            .filter { it.contains(trimmedQuery, ignoreCase = true) }
                                            .take(200)
                                            .joinToString("\n")
                                        matchingLines.ifEmpty { "No preview lines matched '$trimmedQuery'." }
                                    } else {
                                        fullText
                                    }
                                    val capped = if (filteredForPreview.length > 24_000) {
                                        filteredForPreview.take(24_000) + "\n\n... [Preview capped at 24K chars for smooth UI — Export JSON saves full output]"
                                    } else {
                                        filteredForPreview
                                    }
                                    highlightJsonTokens(capped, trimmedQuery, theme)
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(220.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(theme.inputBackground)
                                        .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                                        .padding(10.dp)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    Text(
                                        text = highlightedDisplay,
                                        color = theme.textPrimary,
                                        fontSize = theme.scaledSp(11.5f),
                                        fontFamily = theme.fontFlagCode
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            exportFileNameInput = if (conversionResult?.direction == ConversionDirection.CODE_TO_NAME) {
                                                "Askxtylishh_Named_Backup"
                                            } else {
                                                "Askxtylishh_Coded_Backup"
                                            }
                                            showExportDialog = true
                                        },
                                        modifier = Modifier
                                            .weight(1.3f)
                                            .testTag("button_export_named_json"),
                                        colors = theme.primaryButtonColors(),
                                        shape = RoundedCornerShape(theme.buttonRadius)
                                    ) {
                                        Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Export JSON", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(12.5f))
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            coroutineScope.launch {
                                                val content = withContext(Dispatchers.Default) {
                                                    JsonCodeToNameEngine.getFormattedOutput(conversionResult!!, formatStyle, indentOption)
                                                }
                                                copyTextSafely("Converted JSON", content, "Copied converted JSON to clipboard")
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(theme.buttonRadius),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.textPrimary),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, theme.border)
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Copy All", fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            coroutineScope.launch {
                                                val content = withContext(Dispatchers.Default) {
                                                    JsonCodeToNameEngine.getFormattedOutput(conversionResult!!, formatStyle, indentOption)
                                                }
                                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "application/json"
                                                    putExtra(Intent.EXTRA_TEXT, content)
                                                }
                                                context.startActivity(Intent.createChooser(sendIntent, "Share Converted JSON"))
                                            }
                                        },
                                        modifier = Modifier.weight(0.9f),
                                        shape = RoundedCornerShape(theme.buttonRadius),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.textPrimary),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, theme.border)
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Share", fontFamily = theme.fontButton, fontSize = theme.scaledSp(11.5f))
                                    }
                                }
                            }
                        }
                    }

                    // Section 5: Converted Flag Entries Cards with Filter, Search & Selective Toggle
                    item {
                        val allFlags = conversionResult!!.convertedFlags
                        val convertedCnt = remember(allFlags) { allFlags.count { it.isChanged } }
                        val unmappedCnt = remember(allFlags) { allFlags.count { !it.isMapped || it.unmappedSubFlags > 0 } }
                        val unchangedCnt = remember(allFlags) { allFlags.count { !it.isChanged } }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "CONVERTED ENTRIES (${filteredConvertedFlags.size}/${allFlags.size}) — Tap Exclude/Include",
                                    color = theme.textTertiary,
                                    fontFamily = theme.fontCategoryHeader,
                                    fontSize = theme.scaledSp(11f),
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val filterCounts = listOf(
                                    ConvertedEntryFilter.ALL to allFlags.size,
                                    ConvertedEntryFilter.CONVERTED to convertedCnt,
                                    ConvertedEntryFilter.UNMAPPED to unmappedCnt,
                                    ConvertedEntryFilter.UNCHANGED to unchangedCnt
                                )
                                filterCounts.forEach { (f, cnt) ->
                                    val selected = entryFilter == f
                                    FilterChip(
                                        selected = selected,
                                        onClick = { entryFilter = f },
                                        label = { Text("${f.label} ($cnt)", fontFamily = theme.fontButton, fontSize = theme.scaledSp(11f)) },
                                        shape = RoundedCornerShape(8.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = theme.cardHover,
                                            labelColor = theme.textSecondary,
                                            selectedContainerColor = theme.accentContainer,
                                            selectedLabelColor = theme.accent
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = selected,
                                            borderColor = theme.border,
                                            selectedBorderColor = theme.accent
                                        ),
                                        modifier = Modifier.height(30.dp).testTag("c2n_filter_${f.name.lowercase()}")
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = searchConvertedQuery,
                                onValueChange = { searchConvertedQuery = it },
                                placeholder = {
                                    Text("Search universal or subflag name/code...", color = theme.textTertiary, fontFamily = theme.fontInput, fontSize = theme.scaledSp(12f))
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Search, contentDescription = null, tint = theme.textSecondary, modifier = Modifier.size(16.dp))
                                },
                                trailingIcon = {
                                    if (searchConvertedQuery.isNotEmpty()) {
                                        IconButton(onClick = { searchConvertedQuery = "" }) {
                                            Icon(Icons.Default.Clear, contentDescription = null, tint = theme.textSecondary, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp),
                                shape = RoundedCornerShape(theme.searchRadius),
                                colors = theme.outlinedFieldColors(theme.cardContainerColor())
                            )
                        }
                    }

                    val visibleConverted = filteredConvertedFlags.take(convertedVisibleLimit)

                    itemsIndexed(
                        items = visibleConverted,
                        key = { idx, f -> "c2n_${f.numericCode}_$idx" }
                    ) { _, flag ->
                        ConvertedFlagCard(
                            flag = flag,
                            category = advancedResult?.flagCategories?.get(flag.numericCode) ?: "Other",
                            excludedSubFlagKeys = conversionOptions.excludedSubFlagKeys,
                            onCopyEntry = {
                                val flagBlock = "\"${flag.formattedKey}\": [\n  " +
                                    flag.subFlags.joinToString(",\n  ") { "\"${it.formattedOutputString}\"" } +
                                    "\n]"
                                copyTextSafely("Flag Entry", flagBlock, "Copied entry ${flag.formattedKey}")
                            },
                            onCopySubFlag = { sub ->
                                copyTextSafely("Subflag", "\"${sub.formattedOutputString}\"", "Copied subflag ${sub.formattedOutputString}")
                            },
                            onToggleExcludeSubFlag = { sub ->
                                val key = "${flag.numericCode}::${sub.numericCode}"
                                val nextEx = conversionOptions.excludedSubFlagKeys.toMutableSet()
                                if (!nextEx.add(key)) nextEx.remove(key)
                                val nextOpts = conversionOptions.copy(excludedSubFlagKeys = nextEx)
                                conversionOptions = nextOpts
                                executeConversion(nextOpts)
                            }
                        )
                    }

                    if (convertedVisibleLimit < filteredConvertedFlags.size) {
                        item(key = "c2n_load_more") {
                            OutlinedButton(
                                onClick = { convertedVisibleLimit += 60 },
                                modifier = Modifier.fillMaxWidth().testTag("button_c2n_load_more"),
                                shape = RoundedCornerShape(theme.buttonRadius),
                                border = androidx.compose.foundation.BorderStroke(1.dp, theme.border)
                            ) {
                                Text(
                                    text = "Show 60 more entries (${filteredConvertedFlags.size - visibleConverted.size} remaining)",
                                    color = theme.accent,
                                    fontFamily = theme.fontButton,
                                    fontSize = theme.scaledSp(12f),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            } else if (activeSubTab == CodeToNameSubTab.BATCH) {
                item {
                    CodeToNameBatchQueueCard(
                        queue = batchQueue,
                        isBatchRunning = isBatchRunning,
                        isPaused = isBatchPaused,
                        onAddFiles = { batchImportLauncher.launch(arrayOf("application/json", "*/*")) },
                        onStartBatch = { retryFailed -> executeBatchConversion(retryFailed) },
                        onPauseResume = { if (batchSignal.isPaused.value) batchSignal.resume() else batchSignal.pause() },
                        onCancelBatch = { batchSignal.cancel() },
                        onMoveItem = { idx, delta -> batchQueue = CodeToNameAdvancedEngine.moveBatchQueueItem(batchQueue, idx, delta) },
                        onRemoveItem = { id -> batchQueue = batchQueue.filterNot { it.id == id } },
                        onExportItemResult = { item ->
                            pendingBatchExportItem = item
                            val base = item.fileName.removeSuffix(".json")
                            batchExportSingleLauncher.launch("${base}_named.json")
                        },
                        onExportSummary = {
                            quickExportTitle = "Batch Conversion Summary"
                            quickExportContent = CodeToNameAdvancedEngine.generateBatchSummaryReport(batchQueue, asJson = true)
                            quickExportSuggestedFile = "c2n_batch_summary.json"
                        }
                    )
                }
            } else if (activeSubTab == CodeToNameSubTab.OVERRIDES_DIFF) {
                item {
                    CodeToNameManualOverridesCard(
                        corrections = manualCorrections,
                        unmappedItems = conversionResult?.unmappedItems.orEmpty(),
                        onAddOrUpdateCorrection = { corr ->
                            val next = manualCorrections.filterNot {
                                it.scope == corr.scope && it.universalCode == corr.universalCode && it.subFlagCode == corr.subFlagCode
                            } + corr
                            manualCorrections = next
                            CodeToNameAdvancedEngine.saveManualCorrections(context, next)
                            if (inputJsonText.isNotBlank()) executeConversion()
                        },
                        onDeleteCorrection = { id ->
                            val next = manualCorrections.filterNot { it.id == id }
                            manualCorrections = next
                            CodeToNameAdvancedEngine.saveManualCorrections(context, next)
                            if (inputJsonText.isNotBlank()) executeConversion()
                        },
                        onExportCorrections = {
                            quickExportTitle = "Manual Code Overrides (${manualCorrections.size})"
                            quickExportContent = CodeToNameAdvancedEngine.exportManualCorrectionsAsMappingJson(manualCorrections)
                            quickExportSuggestedFile = "manual_code_overrides.json"
                        }
                    )
                }
                val diffs = advancedResult?.diffItems.orEmpty()
                if (diffs.isEmpty()) {
                    item {
                        ToolEmptyStateCard(
                            icon = Icons.Default.CompareArrows,
                            title = "No Structured Diff Available Yet",
                            subtitle = "Run a conversion on the Single Convert tab to inspect every universal and subflag mapping replacement here.",
                            testTag = "c2n_diff_empty"
                        )
                    }
                } else {
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
                            colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
                            shape = RoundedCornerShape(theme.cardRadius)
                        ) {
                            Column(modifier = Modifier.padding(theme.cardPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "STRUCTURED REPLACEMENT DIFF (${diffs.size})",
                                    color = theme.textTertiary,
                                    fontFamily = theme.fontCategoryHeader,
                                    fontSize = theme.scaledSp(11f),
                                    fontWeight = FontWeight.Bold
                                )
                                diffs.take(100).forEach { d ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(theme.inputBackground)
                                            .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                                            .padding(8.dp)
                                    ) {
                                        Text("${d.scope} • ${d.category} • #${d.parentCode}", color = theme.infoColor, fontFamily = theme.fontBody, fontSize = theme.scaledSp(10.5f), fontWeight = FontWeight.Bold)
                                        Text("- ${d.originalKeyOrEntry}", color = theme.errorColor, fontSize = theme.scaledSp(11f), fontFamily = theme.fontFlagCode)
                                        Text("+ ${d.convertedKeyOrEntry}", color = theme.accent, fontSize = theme.scaledSp(11f), fontFamily = theme.fontFlagCode)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (recentFiles.isEmpty() && recentOps.isEmpty()) {
                    item {
                        ToolEmptyStateCard(
                            icon = Icons.Default.History,
                            title = "No Recent Code-to-Name Activity",
                            subtitle = "Imported files, single conversions, exports, and batch runs will appear here.",
                            testTag = "c2n_recent_empty"
                        )
                    }
                } else {
                    item {
                        RecentActivityDrawerCard(
                            recentFiles = recentFiles,
                            recentOps = recentOps,
                            testTag = "c2n_recent_drawer"
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    // Modal: Unmapped Codes Report
    if (showUnmappedReportDialog && conversionResult != null) {
        val unmappedItems = conversionResult!!.unmappedItems
        Dialog(onDismissRequest = { showUnmappedReportDialog = false }) {
            ScreenThemeScope(AppScreenTarget.DIALOGS) {
                val dlgTheme = LocalMetaTheme.current
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(dlgTheme.cardBorderWidth, dlgTheme.border, RoundedCornerShape(dlgTheme.dialogRadius)),
                    colors = CardDefaults.cardColors(containerColor = dlgTheme.dialog),
                    shape = RoundedCornerShape(dlgTheme.dialogRadius)
                ) {
                    Column(
                        modifier = Modifier.padding(dlgTheme.dialogPadding),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Unmapped Codes Report",
                                color = dlgTheme.textPrimary,
                                fontFamily = dlgTheme.fontDialog,
                                fontSize = dlgTheme.scaledSp(16f),
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = { showUnmappedReportDialog = false }) {
                                Icon(Icons.Default.Close, contentDescription = "Close", tint = dlgTheme.textSecondary)
                            }
                        }

                        Text(
                            text = "${unmappedItems.size} codes were not found in ${when (selectedMappingSource) {
                                CodeToNameMappingSource.BUILT_IN -> "Askxtylishh.json"
                                CodeToNameMappingSource.CUSTOM -> "Custom Mapping"
                                CodeToNameMappingSource.IMPORTED_LOCAL -> localImportedFileName ?: "Imported Local Mapping"
                            }}.",
                            color = dlgTheme.textSecondary,
                            fontFamily = dlgTheme.fontBody,
                            fontSize = dlgTheme.scaledSp(12f)
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(240.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(dlgTheme.inputBackground)
                                .padding(8.dp)
                        ) {
                            if (unmappedItems.isEmpty()) {
                                Text(
                                    text = "All flags and subflags were successfully mapped!",
                                    color = dlgTheme.accent,
                                    fontFamily = dlgTheme.fontBody,
                                    fontSize = dlgTheme.scaledSp(12f)
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    itemsIndexed(
                                        items = unmappedItems,
                                        key = { idx, item -> "unm_${item.universalCode}_${item.subFlagCode}_$idx" }
                                    ) { _, item ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = if (item.isUniversalUnmapped) "Universal Code: ${item.universalCode}" else "Subflag: ${item.subFlagCode} (Under: ${item.universalName ?: item.universalCode})",
                                                    color = dlgTheme.warningColor,
                                                    fontFamily = dlgTheme.fontBody,
                                                    fontSize = dlgTheme.scaledSp(11.5f),
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(text = "Entry: ${item.rawEntry}", color = dlgTheme.textTertiary, fontFamily = dlgTheme.fontBody, fontSize = dlgTheme.scaledSp(10.5f))
                                            }
                                            IconButton(
                                                onClick = {
                                                    val toCopy = if (item.isUniversalUnmapped) item.universalCode else "${item.subFlagCode}"
                                                    copyTextSafely("Unmapped Code", toCopy, "Copied $toCopy")
                                                },
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Icon(Icons.Default.ContentCopy, contentDescription = null, tint = dlgTheme.textSecondary, modifier = Modifier.size(14.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val report = unmappedItems.joinToString("\n") {
                                        if (it.isUniversalUnmapped) "Universal: ${it.universalCode} (${it.rawEntry})"
                                        else "Subflag: ${it.subFlagCode} in ${it.universalCode} (${it.rawEntry})"
                                    }
                                    copyTextSafely("Unmapped Report", report, "Copied unmapped report")
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(dlgTheme.buttonRadius),
                                colors = dlgTheme.actionButtonColors()
                            ) {
                                Text("Copy List", fontFamily = dlgTheme.fontButton, fontSize = dlgTheme.scaledSp(12f))
                            }

                            Button(
                                onClick = { showUnmappedReportDialog = false },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(dlgTheme.buttonRadius),
                                colors = dlgTheme.primaryButtonColors()
                            ) {
                                Text("Done", fontFamily = dlgTheme.fontButton, fontWeight = FontWeight.Bold, fontSize = dlgTheme.scaledSp(12f))
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal: Individual Code Lookup (Debounced O(1) MappingIndex lookup off-Main)
    if (showLookupDialog) {
        var lookupQuery by remember { mutableStateOf("") }
        var lookupResults by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
        val activeIdx = when (selectedMappingSource) {
            CodeToNameMappingSource.IMPORTED_LOCAL -> localImportedIndex ?: builtInIndex
            CodeToNameMappingSource.CUSTOM -> customIndex ?: builtInIndex
            CodeToNameMappingSource.BUILT_IN -> builtInIndex
        }

        LaunchedEffect(lookupQuery, activeMappingFlags, activeIdx) {
            if (lookupQuery.isBlank()) {
                lookupResults = emptyList()
                return@LaunchedEffect
            }
            delay(180L)
            lookupResults = withContext(Dispatchers.Default) {
                ensureActive()
                JsonCodeToNameEngine.lookupCode(lookupQuery, activeMappingFlags, mappingIndex = activeIdx)
            }
        }

        Dialog(onDismissRequest = { showLookupDialog = false }) {
            ScreenThemeScope(AppScreenTarget.DIALOGS) {
                val dlgTheme = LocalMetaTheme.current
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(dlgTheme.cardBorderWidth, dlgTheme.border, RoundedCornerShape(dlgTheme.dialogRadius)),
                    colors = CardDefaults.cardColors(containerColor = dlgTheme.dialog),
                    shape = RoundedCornerShape(dlgTheme.dialogRadius)
                ) {
                    Column(
                        modifier = Modifier.padding(dlgTheme.dialogPadding),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Individual Code Lookup",
                                color = dlgTheme.textPrimary,
                                fontFamily = dlgTheme.fontDialog,
                                fontSize = dlgTheme.scaledSp(16f),
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = { showLookupDialog = false }) {
                                Icon(Icons.Default.Close, contentDescription = "Close", tint = dlgTheme.textSecondary)
                            }
                        }

                        OutlinedTextField(
                            value = lookupQuery,
                            onValueChange = { lookupQuery = it },
                            placeholder = { Text("Enter numeric universal or subflag code...", fontFamily = dlgTheme.fontInput, fontSize = dlgTheme.scaledSp(12f)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(dlgTheme.searchRadius),
                            colors = dlgTheme.outlinedFieldColors(dlgTheme.inputBackground)
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(dlgTheme.inputBackground)
                                .padding(10.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            if (lookupQuery.isBlank()) {
                                Text("Type any code to find its mapped name.", color = dlgTheme.textTertiary, fontFamily = dlgTheme.fontBody, fontSize = dlgTheme.scaledSp(12f))
                            } else if (lookupResults.isEmpty()) {
                                Text("No mapping found for code '$lookupQuery'.", color = dlgTheme.warningColor, fontFamily = dlgTheme.fontBody, fontSize = dlgTheme.scaledSp(12f))
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    lookupResults.forEach { (title, subtitle) ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(text = title, color = dlgTheme.accent, fontFamily = dlgTheme.fontBody, fontSize = dlgTheme.scaledSp(12.5f), fontWeight = FontWeight.Bold)
                                                Text(text = subtitle, color = dlgTheme.textSecondary, fontFamily = dlgTheme.fontBody, fontSize = dlgTheme.scaledSp(11f))
                                            }
                                            IconButton(
                                                onClick = {
                                                    copyTextSafely("Lookup Name", title.substringAfter(": ").trim(), "Copied name")
                                                },
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Icon(Icons.Default.ContentCopy, contentDescription = null, tint = dlgTheme.textSecondary, modifier = Modifier.size(14.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = { showLookupDialog = false },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(dlgTheme.buttonRadius),
                            colors = dlgTheme.primaryButtonColors()
                        ) {
                            Text("Close", fontFamily = dlgTheme.fontButton, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    // Modal: Conversion History
    if (showHistoryDialog) {
        var historyList by remember { mutableStateOf<List<ConversionHistoryItem>>(emptyList()) }
        LaunchedEffect(showHistoryDialog) {
            historyList = withContext(Dispatchers.IO) { loadConversionHistory(prefs) }
        }

        Dialog(onDismissRequest = { showHistoryDialog = false }) {
            ScreenThemeScope(AppScreenTarget.DIALOGS) {
                val dlgTheme = LocalMetaTheme.current
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(dlgTheme.cardBorderWidth, dlgTheme.border, RoundedCornerShape(dlgTheme.dialogRadius)),
                    colors = CardDefaults.cardColors(containerColor = dlgTheme.dialog),
                    shape = RoundedCornerShape(dlgTheme.dialogRadius)
                ) {
                    Column(
                        modifier = Modifier.padding(dlgTheme.dialogPadding),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Conversion History",
                                color = dlgTheme.textPrimary,
                                fontFamily = dlgTheme.fontDialog,
                                fontSize = dlgTheme.scaledSp(16f),
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = { showHistoryDialog = false }) {
                                Icon(Icons.Default.Close, contentDescription = "Close", tint = dlgTheme.textSecondary)
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(240.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(dlgTheme.inputBackground)
                                .padding(8.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            if (historyList.isEmpty()) {
                                Text("No conversions recorded yet.", color = dlgTheme.textTertiary, fontFamily = dlgTheme.fontBody, fontSize = dlgTheme.scaledSp(12f))
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    historyList.forEach { h ->
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(dlgTheme.cardHover)
                                                .padding(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(text = h.sourceFileName, color = dlgTheme.textPrimary, fontFamily = dlgTheme.fontBody, fontSize = dlgTheme.scaledSp(12f), fontWeight = FontWeight.Bold)
                                                Text(text = "${String.format("%.1f", h.coveragePercentage)}%", color = dlgTheme.accent, fontFamily = dlgTheme.fontBody, fontSize = dlgTheme.scaledSp(12f), fontWeight = FontWeight.Bold)
                                            }
                                            Text(text = "Source: ${h.mappingSourceName} • ${h.totalUniversal} flags, ${h.totalSubFlags} subflags", color = dlgTheme.textSecondary, fontFamily = dlgTheme.fontBody, fontSize = dlgTheme.scaledSp(11f))
                                            Text(text = java.text.DateFormat.getDateTimeInstance().format(java.util.Date(h.timestamp)), color = dlgTheme.textTertiary, fontFamily = dlgTheme.fontBody, fontSize = dlgTheme.scaledSp(10f))
                                        }
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = { showHistoryDialog = false },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(dlgTheme.buttonRadius),
                            colors = dlgTheme.primaryButtonColors()
                        ) {
                            Text("Close", fontFamily = dlgTheme.fontButton, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    // Modal: Export Dialog
    if (showExportDialog && conversionResult != null) {
        Dialog(onDismissRequest = { showExportDialog = false }) {
            ScreenThemeScope(AppScreenTarget.DIALOGS) {
                val dlgTheme = LocalMetaTheme.current
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(dlgTheme.cardBorderWidth, dlgTheme.border, RoundedCornerShape(dlgTheme.dialogRadius)),
                    colors = CardDefaults.cardColors(containerColor = dlgTheme.dialog),
                    shape = RoundedCornerShape(dlgTheme.dialogRadius)
                ) {
                    Column(
                        modifier = Modifier.padding(dlgTheme.dialogPadding),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Export Name-Based JSON",
                            color = dlgTheme.textPrimary,
                            fontFamily = dlgTheme.fontDialog,
                            fontSize = dlgTheme.scaledSp(16f),
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Specify a file name to save the converted JSON backup to your device.",
                            color = dlgTheme.textSecondary,
                            fontFamily = dlgTheme.fontBody,
                            fontSize = dlgTheme.scaledSp(12f)
                        )

                        OutlinedTextField(
                            value = exportFileNameInput,
                            onValueChange = { exportFileNameInput = it },
                            label = { Text("Output Filename") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_export_named_filename"),
                            colors = dlgTheme.outlinedFieldColors(dlgTheme.inputBackground),
                            shape = RoundedCornerShape(dlgTheme.searchRadius)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showExportDialog = false },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(dlgTheme.buttonRadius),
                                border = androidx.compose.foundation.BorderStroke(1.dp, dlgTheme.border)
                            ) {
                                Text("Cancel", color = dlgTheme.textSecondary, fontFamily = dlgTheme.fontButton, fontSize = dlgTheme.scaledSp(12f))
                            }

                            Button(
                                onClick = {
                                    val cleanName = exportFileNameInput.trim().ifEmpty { "Askxtylishh_Named_Backup" }
                                    val finalName = if (cleanName.endsWith(".json")) cleanName else "$cleanName.json"
                                    exportLauncher.launch(finalName)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("button_confirm_export_named_json"),
                                colors = dlgTheme.primaryButtonColors(),
                                shape = RoundedCornerShape(dlgTheme.buttonRadius)
                            ) {
                                Text("Save File", fontFamily = dlgTheme.fontButton, fontWeight = FontWeight.Bold, fontSize = dlgTheme.scaledSp(12f))
                            }
                        }
                    }
                }
            }
        }
    }

    if (quickExportTitle != null) {
        QuickTextExportModal(
            title = quickExportTitle!!,
            content = quickExportContent,
            onCopy = {
                copyTextSafely("Report", quickExportContent, "Copied report to clipboard")
            },
            onShare = {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, quickExportContent)
                    putExtra(Intent.EXTRA_SUBJECT, quickExportTitle)
                }
                context.startActivity(Intent.createChooser(intent, quickExportTitle))
            },
            onSaveToDevice = {
                quickReportExportLauncher.launch(quickExportSuggestedFile)
            },
            onDismiss = { quickExportTitle = null }
        )
    }
}

@Composable
private fun StatBox(
    label: String,
    value: String,
    color: Color? = null,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(theme.inputBackground)
            .border(1.dp, theme.border, RoundedCornerShape(8.dp))
            .padding(vertical = 8.dp, horizontal = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = value, color = color ?: theme.textPrimary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(13f), fontWeight = FontWeight.Bold)
            Text(text = label, color = theme.textTertiary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(9.5f), maxLines = 1)
        }
    }
}

@Composable
private fun ViewModeTab(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) theme.accentContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            color = if (selected) theme.accent else theme.textSecondary,
            fontFamily = theme.fontButton,
            fontSize = theme.scaledSp(11f),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
private fun ConvertedFlagCard(
    flag: com.example.model.ConvertedUniversalFlag,
    category: String,
    excludedSubFlagKeys: Set<String>,
    onCopyEntry: () -> Unit,
    onCopySubFlag: (com.example.model.ConvertedSubFlag) -> Unit,
    onToggleExcludeSubFlag: (com.example.model.ConvertedSubFlag) -> Unit
) {
    val theme = LocalMetaTheme.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
        colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
        shape = RoundedCornerShape(theme.cardRadius)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = buildHighlightedMappingToken(flag.formattedKey, flag.isMapped, flag.isChanged, theme),
                        fontSize = theme.scaledSp(13f),
                        fontWeight = FontWeight.Bold,
                        fontFamily = theme.fontFlagCode
                    )
                    Text(
                        text = "Original: ${flag.originalKey} • $category • ${flag.subFlags.size} subflags (${flag.mappedSubFlags} mapped)",
                        color = theme.textSecondary,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(11f)
                    )
                }

                IconButton(onClick = onCopyEntry, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy Flag", tint = theme.accent, modifier = Modifier.size(15.dp))
                }
            }

            HorizontalDivider(color = theme.divider)

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                flag.subFlags.forEach { sub ->
                    val isExcluded = excludedSubFlagKeys.contains("${flag.numericCode}::${sub.numericCode}")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(theme.inputBackground)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = buildHighlightedMappingToken(sub.formattedOutputString, sub.isMapped, sub.isChanged, theme),
                            fontSize = theme.scaledSp(11.5f),
                            fontFamily = theme.fontFlagCode,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (isExcluded) "Include" else "Exclude",
                            color = if (isExcluded) theme.accent else theme.textTertiary,
                            fontFamily = theme.fontButton,
                            fontSize = theme.scaledSp(10f),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { onToggleExcludeSubFlag(sub) }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                        IconButton(onClick = { onCopySubFlag(sub) }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = theme.textSecondary, modifier = Modifier.size(12.dp))
                        }
                    }
                }
            }
        }
    }
}

private fun buildHighlightedMappingToken(
    token: String,
    isMapped: Boolean,
    isChanged: Boolean,
    theme: ResolvedMetaTheme
): AnnotatedString {
    val colonIdx = token.indexOf(':')
    return buildAnnotatedString {
        if (!isMapped) {
            withStyle(SpanStyle(color = theme.warningColor)) { append(token) }
            return@buildAnnotatedString
        }
        if (colonIdx < 0) {
            withStyle(SpanStyle(color = if (isChanged) theme.accent else theme.textPrimary)) { append(token) }
            return@buildAnnotatedString
        }
        val codePart = token.substring(0, colonIdx)
        val rest = token.substring(colonIdx)
        withStyle(SpanStyle(color = theme.infoColor, fontWeight = FontWeight.Bold)) { append(codePart) }
        withStyle(SpanStyle(color = if (isChanged) theme.accent else theme.textPrimary)) { append(rest) }
    }
}

private fun highlightJsonTokens(
    raw: String,
    searchHighlight: String = "",
    theme: ResolvedMetaTheme
): AnnotatedString {
    val capped = if (raw.length > 24_000) raw.take(24_000) else raw
    val keyRegex = Regex("\"([^\"\\\\]|\\\\.)*\"(?=\\s*:)")
    val searchLower = searchHighlight.trim()
    val highlightBg = theme.searchHighlight
    val highlightBgLong = highlightBg.toArgb().toLong() and 0xFFFFFFFFL
    val highlightFg = Color(
        ThemeColorMath.ensureReadableForeground(
            if (ThemeColorMath.isLightColor(highlightBgLong)) 0xFF0F172AL else 0xFFFFFFFFL,
            highlightBgLong,
            4.5f
        )
    )
    return buildAnnotatedString {
        var cursor = 0
        for (m in keyRegex.findAll(capped)) {
            if (m.range.first > cursor) {
                appendStyledValueSlice(capped.substring(cursor, m.range.first), theme)
            }
            val keyText = m.value
            val hasNameSuffix = keyText.length > 3 && keyText.contains(':') && !keyText.endsWith(":\"")
            withStyle(SpanStyle(color = if (hasNameSuffix) theme.accent else theme.infoColor, fontWeight = FontWeight.Medium)) {
                append(keyText)
            }
            cursor = m.range.last + 1
        }
        if (cursor < capped.length) {
            appendStyledValueSlice(capped.substring(cursor), theme)
        }
        if (searchLower.isNotEmpty()) {
            var idx = capped.indexOf(searchLower, ignoreCase = true)
            var count = 0
            while (idx >= 0 && count < 100) {
                addStyle(
                    style = SpanStyle(
                        color = highlightFg,
                        background = highlightBg,
                        fontWeight = FontWeight.Bold
                    ),
                    start = idx,
                    end = (idx + searchLower.length).coerceAtMost(capped.length)
                )
                idx = capped.indexOf(searchLower, startIndex = idx + searchLower.length, ignoreCase = true)
                count++
            }
        }
    }
}

private fun AnnotatedString.Builder.appendStyledValueSlice(
    slice: String,
    theme: ResolvedMetaTheme
) {
    if (slice.contains("true") || slice.contains("false")) {
        val boolRegex = Regex("\\b(true|false)\\b")
        var pos = 0
        for (m in boolRegex.findAll(slice)) {
            if (m.range.first > pos) {
                withStyle(SpanStyle(color = theme.textPrimary)) { append(slice.substring(pos, m.range.first)) }
            }
            val c = if (m.value == "true") theme.accent else theme.warningColor
            withStyle(SpanStyle(color = c, fontWeight = FontWeight.SemiBold)) { append(m.value) }
            pos = m.range.last + 1
        }
        if (pos < slice.length) {
            withStyle(SpanStyle(color = theme.textPrimary)) { append(slice.substring(pos)) }
        }
    } else {
        withStyle(SpanStyle(color = theme.textPrimary)) { append(slice) }
    }
}

private fun saveConversionHistory(
    prefs: android.content.SharedPreferences,
    fileName: String,
    mapping: String,
    stats: com.example.model.ConversionAnalysisStats
) {
    try {
        val existing = prefs.getString("history_items", "") ?: ""
        val itemStr = "$fileName|#|$mapping|#|${stats.totalUniversalFlags}|#|${stats.totalSubFlags}|#|${stats.mappingCoveragePercentage}|#|${System.currentTimeMillis()}"
        val updated = if (existing.isEmpty()) itemStr else "$itemStr\n$existing"
        val limited = updated.lines().take(20).joinToString("\n")
        prefs.edit().putString("history_items", limited).apply()
    } catch (_: Exception) {}
}

private fun loadConversionHistory(prefs: android.content.SharedPreferences): List<ConversionHistoryItem> {
    val raw = prefs.getString("history_items", "") ?: ""
    if (raw.isBlank()) return emptyList()

    return raw.lines().mapNotNull { line ->
        val parts = line.split("|#|")
        if (parts.size >= 6) {
            ConversionHistoryItem(
                sourceFileName = parts[0],
                mappingSourceName = parts[1],
                totalUniversal = parts[2].toIntOrNull() ?: 0,
                totalSubFlags = parts[3].toIntOrNull() ?: 0,
                coveragePercentage = parts[4].toFloatOrNull() ?: 0f,
                timestamp = parts[5].toLongOrNull() ?: 0L
            )
        } else null
    }
}
