package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BatchControlSignal
import com.example.data.IBackupAdvancedEngine
import com.example.data.IBackupConverterEngine
import com.example.data.MetaToolsSharedUtils
import com.example.data.RecentFileEntry
import com.example.data.RecentOperationEntry
import com.example.data.StreamingJsonIo
import com.example.data.perf.OperationProgressState
import com.example.data.perf.PerformanceDiagnosticsManager
import com.example.data.perf.ProcessingStage
import com.example.model.BatchItemStatus
import com.example.model.ConversionMode
import com.example.model.ConverterState
import com.example.model.IBackupBatchQueueItem
import com.example.model.IBackupComparisonResult
import com.example.model.IBackupConversionVerification
import com.example.model.IBackupHistoryRecord
import com.example.model.IBackupInfo
import com.example.model.IBackupMetadataPreset
import com.example.model.IBackupRecoverySession
import com.example.model.IBackupStructureAnalysis
import com.example.model.IBackupValidationReport
import com.example.model.JsonFormatStyle
import com.example.ui.components.BannerTone
import com.example.ui.components.IBackupBatchQueueCard
import com.example.ui.components.IBackupHistoryCard
import com.example.ui.components.IBackupMetadataPresetsAndTemplatesCard
import com.example.ui.components.IBackupValidationAndStructureCard
import com.example.ui.components.IBackupVerificationAndDiffCard
import com.example.ui.components.OperationProgressBanner
import com.example.ui.components.QuickTextExportModal
import com.example.ui.components.RecentActivityDrawerCard
import com.example.ui.components.ToolEmptyStateCard
import com.example.ui.components.ToolSubTabItem
import com.example.ui.components.ToolSubTabStrip
import com.example.ui.components.ValidationNoticeBanner
import com.example.ui.theme.LocalMetaTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private enum class IBackupSubTab {
    SINGLE,
    BATCH,
    VALIDATE_DIFF,
    PRESETS_HISTORY
}

@Composable
fun IBackupConverterScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    val hasPhoto = !theme.activePhoto.internalFilePath.isNullOrBlank()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    var activeSubTab by remember { mutableStateOf(IBackupSubTab.SINGLE) }
    var state by remember { mutableStateOf(ConverterState()) }
    var showAdvancedMetadata by remember { mutableStateOf(false) }
    var showRawOutputPreview by remember { mutableStateOf(false) }
    var loadedInputByteSize by remember { mutableLongStateOf(0L) }

    // Advanced Feature State (loaded off-Main on mount)
    var formatStyle by remember { mutableStateOf(JsonFormatStyle.PRETTY) }
    var presets by remember { mutableStateOf<List<IBackupMetadataPreset>>(emptyList()) }
    var historyRecords by remember { mutableStateOf<List<IBackupHistoryRecord>>(emptyList()) }
    var recoverySession by remember { mutableStateOf<IBackupRecoverySession?>(null) }
    var recentFiles by remember { mutableStateOf<List<RecentFileEntry>>(emptyList()) }
    var recentOps by remember { mutableStateOf<List<RecentOperationEntry>>(emptyList()) }

    var verificationResult by remember { mutableStateOf<IBackupConversionVerification?>(null) }
    var comparisonResult by remember { mutableStateOf<IBackupComparisonResult?>(null) }
    var structureAnalysis by remember { mutableStateOf<IBackupStructureAnalysis?>(null) }
    var extractedInfo by remember { mutableStateOf<IBackupInfo?>(null) }
    var validationReport by remember { mutableStateOf<IBackupValidationReport?>(null) }

    var activeJob by remember { mutableStateOf<Job?>(null) }
    var operationProgress by remember { mutableStateOf<OperationProgressState?>(null) }

    // Batch Queue State
    var batchQueue by remember { mutableStateOf<List<IBackupBatchQueueItem>>(emptyList()) }
    var isBatchRunning by remember { mutableStateOf(false) }
    val batchControlSignal = remember { BatchControlSignal() }
    val isBatchPaused by batchControlSignal.isPaused.collectAsStateWithLifecycle()
    var pendingBatchSaveItem by remember { mutableStateOf<IBackupBatchQueueItem?>(null) }

    // Quick Export Modal State (Batch summary / Presets JSON)
    var quickModalTitle by remember { mutableStateOf<String?>(null) }
    var quickModalContent by remember { mutableStateOf("") }
    var quickModalSuggestedName by remember { mutableStateOf("export.json") }

    // Initial preferences/history load off-Main
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            presets = IBackupAdvancedEngine.loadMetadataPresets(context)
            historyRecords = IBackupAdvancedEngine.loadConversionHistory(context)
            recoverySession = IBackupAdvancedEngine.loadRecoverySession(context)
            recentFiles = MetaToolsSharedUtils.getRecentFiles(context, "ibackup_converter")
            recentOps = MetaToolsSharedUtils.getRecentOperations(context, "ibackup_converter")
        }
    }

    // Live structural analysis & validation (debounced on Dispatchers.Default)
    val draftInfo = remember(
        state.inputBackupName,
        state.inputAuthor,
        state.inputVersion,
        state.inputChangelog,
        state.inputBackupId,
        state.inputAuthorId
    ) {
        IBackupInfo(
            id = state.inputBackupId.toLongOrNull() ?: 100001L,
            releaseId = IBackupConverterEngine.generateReleaseId(),
            name = state.inputBackupName.trim().ifEmpty { state.sourceFileName?.substringBeforeLast('.') ?: "MetaConfig" },
            author = state.inputAuthor.trim().ifEmpty { "MetaTools User" },
            authorId = state.inputAuthorId.toLongOrNull() ?: 0L,
            version = state.inputVersion.trim().ifEmpty { "1" },
            releaseDate = IBackupConverterEngine.generateUtcTimestamp(),
            changelog = state.inputChangelog.trim()
        )
    }

    LaunchedEffect(state.rawInputContent, state.mode, draftInfo) {
        val raw = state.rawInputContent
        if (raw.isBlank()) {
            structureAnalysis = null
            extractedInfo = null
            validationReport = null
            return@LaunchedEffect
        }
        delay(280L)
        withContext(Dispatchers.Default) {
            ensureActive()
            val struct = IBackupAdvancedEngine.analyzeStructure(raw)
            ensureActive()
            val info = IBackupAdvancedEngine.extractMetadataInfo(raw)
            ensureActive()
            val report = IBackupAdvancedEngine.validateIBackupOrJson(raw, state.mode, draftInfo)
            structureAnalysis = struct
            extractedInfo = info
            validationReport = report
        }
    }

    fun copyToClipboard(text: String, message: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("MetaTools", text))
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    fun shareText(text: String, subject: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(sendIntent, subject))
    }

    // Intercept back button to return to Tools overview
    BackHandler {
        onBack()
    }

    fun cancelActiveJob() {
        activeJob?.cancel(CancellationException("User cancelled"))
        activeJob = null
        state = state.copy(isProcessing = false)
        operationProgress?.jobId?.let { PerformanceDiagnosticsManager.cancelJob(it) }
        operationProgress = OperationProgressState(
            isActive = false,
            stage = ProcessingStage.CANCELLED,
            toolId = "ibackup_converter",
            detail = "Operation cancelled",
            isCancelled = true
        )
    }

    // SAF Import Launcher (Single file)
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            activeJob?.cancel(CancellationException("Superseded by new import"))
            val jobId = PerformanceDiagnosticsManager.startJob(
                toolId = "ibackup_converter",
                title = "Import Backup File",
                stage = ProcessingStage.READING_FILE
            )
            val job = coroutineScope.launch {
                state = state.copy(isProcessing = true, errorMessage = null)
                operationProgress = OperationProgressState(
                    isActive = true,
                    stage = ProcessingStage.READING_FILE,
                    toolId = "ibackup_converter",
                    detail = "Reading selected file...",
                    jobId = jobId
                )
                try {
                    val (desc, content) = withContext(Dispatchers.IO) {
                        StreamingJsonIo.readUriTextStreaming(context, uri, "ibackup_converter")
                    }
                    loadedInputByteSize = desc.byteSize
                    PerformanceDiagnosticsManager.updateJobStage(jobId, ProcessingStage.PARSING_JSON)
                    operationProgress = operationProgress?.copy(
                        stage = ProcessingStage.PARSING_JSON,
                        detail = "Inspecting metadata (${desc.displayName})..."
                    )
                    val parsedInfo = withContext(Dispatchers.Default) {
                        ensureActive()
                        IBackupAdvancedEngine.extractMetadataInfo(content)
                    }
                    val inferredName = parsedInfo?.name?.takeIf { it.isNotBlank() }
                        ?: desc.displayName.substringBeforeLast('.')

                    state = state.copy(
                        sourceFileName = desc.displayName,
                        rawInputContent = content,
                        isProcessing = false,
                        convertedOutput = null,
                        preview = null,
                        inputBackupName = if (state.inputBackupName.isBlank()) inferredName else state.inputBackupName,
                        inputAuthor = if (state.inputAuthor.isBlank() && parsedInfo != null) parsedInfo.author else state.inputAuthor,
                        inputVersion = if (state.inputVersion == "1" && parsedInfo != null && parsedInfo.version.isNotBlank()) parsedInfo.version else state.inputVersion,
                        inputChangelog = if (state.inputChangelog.isBlank() && parsedInfo != null) parsedInfo.changelog else state.inputChangelog
                    )
                    verificationResult = null
                    comparisonResult = null

                    withContext(Dispatchers.IO) {
                        MetaToolsSharedUtils.recordRecentFile(
                            context,
                            RecentFileEntry(
                                toolId = "ibackup_converter",
                                fileName = desc.displayName,
                                uriString = uri.toString(),
                                summary = MetaToolsSharedUtils.formatBytes(desc.byteSize)
                            )
                        )
                        recentFiles = MetaToolsSharedUtils.getRecentFiles(context, "ibackup_converter")
                    }
                    PerformanceDiagnosticsManager.finishJob(jobId, success = true)
                    operationProgress = null
                    Toast.makeText(context, "Loaded ${desc.displayName}", Toast.LENGTH_SHORT).show()
                } catch (_: CancellationException) {
                    PerformanceDiagnosticsManager.finishJob(jobId, success = false, cancelled = true)
                    state = state.copy(isProcessing = false)
                } catch (e: Exception) {
                    PerformanceDiagnosticsManager.recordFailure("ibackup_converter", ProcessingStage.READING_FILE, e)
                    PerformanceDiagnosticsManager.finishJob(jobId, success = false)
                    state = state.copy(
                        isProcessing = false,
                        errorMessage = "Error reading file: ${e.message}"
                    )
                    operationProgress = OperationProgressState(
                        isActive = false,
                        stage = ProcessingStage.FAILED,
                        toolId = "ibackup_converter",
                        errorMessage = e.message
                    )
                }
            }
            PerformanceDiagnosticsManager.attachJobHandle(jobId, job)
            activeJob = job
        }
    }

    // SAF Multi-file Batch Import Launcher
    val batchAddFilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            coroutineScope.launch {
                val added = withContext(Dispatchers.IO) {
                    uris.mapNotNull { uri ->
                        runCatching {
                            val (desc, raw) = StreamingJsonIo.readUriTextStreaming(context, uri, "ibackup_converter")
                            if (raw.isBlank()) null else IBackupAdvancedEngine.createBatchQueueItem(desc.displayName, raw)
                        }.getOrNull()
                    }
                }
                if (added.isNotEmpty()) {
                    batchQueue = batchQueue + added
                    Toast.makeText(context, "Added ${added.size} file(s) to batch queue", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // SAF 2nd File Comparison Launcher
    val compareFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    val (_, secondRaw) = withContext(Dispatchers.IO) {
                        StreamingJsonIo.readUriTextStreaming(context, uri, "ibackup_converter")
                    }
                    val leftPayload = state.rawInputContent.ifBlank { state.convertedOutput.orEmpty() }
                    if (leftPayload.isBlank()) {
                        Toast.makeText(context, "Load a primary file first to compare", Toast.LENGTH_SHORT).show()
                    } else {
                        comparisonResult = withContext(Dispatchers.Default) {
                            IBackupAdvancedEngine.comparePayloads(leftPayload, secondRaw)
                        }
                        Toast.makeText(context, "Comparison generated", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    Toast.makeText(context, "Compare failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // SAF Import Presets JSON Launcher
    val importPresetsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    val (_, raw) = withContext(Dispatchers.IO) {
                        StreamingJsonIo.readUriTextStreaming(context, uri, "ibackup_converter")
                    }
                    val parsed = IBackupAdvancedEngine.parsePresetsJson(raw)
                    if (parsed.isNotEmpty()) {
                        val merged = (parsed + presets).distinctBy { it.id }
                        presets = merged
                        withContext(Dispatchers.IO) {
                            IBackupAdvancedEngine.saveMetadataPresets(context, merged)
                        }
                        Toast.makeText(context, "Imported ${parsed.size} preset(s)", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "No valid presets found in JSON", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    Toast.makeText(context, "Import error: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // SAF Export Launcher (Single Converted Output)
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            if (state.mode == ConversionMode.IBACKUP_TO_JSON) "application/json" else "application/octet-stream"
        )
    ) { uri: Uri? ->
        val outText = state.convertedOutput
        if (uri != null && outText != null) {
            coroutineScope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        StreamingJsonIo.writeTextToUriStreaming(context, uri, outText, "ibackup_converter")
                    }
                    Toast.makeText(context, "Saved file successfully!", Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "Failed to save: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // SAF Batch Item Export Launcher
    val batchSaveItemLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri: Uri? ->
        val item = pendingBatchSaveItem
        if (uri != null && item?.outputContent != null) {
            coroutineScope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        StreamingJsonIo.writeTextToUriStreaming(context, uri, item.outputContent, "ibackup_converter")
                    }
                    Toast.makeText(context, "Saved ${item.suggestedOutputName ?: item.fileName}", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "Save failed: ${e.message}", Toast.LENGTH_LONG).show()
                } finally {
                    pendingBatchSaveItem = null
                }
            }
        } else {
            pendingBatchSaveItem = null
        }
    }

    // SAF Quick Save Modal Launcher
    val quickSaveModalLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri: Uri? ->
        if (uri != null && quickModalTitle != null) {
            coroutineScope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        StreamingJsonIo.writeTextToUriStreaming(context, uri, quickModalContent, "ibackup_converter")
                    }
                    Toast.makeText(context, "Saved $quickModalSuggestedName", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "Save failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun triggerConversion() {
        if (state.rawInputContent.isBlank()) {
            state = state.copy(errorMessage = "Please import a file first before converting.")
            return
        }

        activeJob?.cancel(CancellationException("Restarted conversion"))
        val jobId = PerformanceDiagnosticsManager.startJob(
            toolId = "ibackup_converter",
            title = "Convert ${state.sourceFileName ?: "Backup"}",
            stage = ProcessingStage.GENERATING_OUTPUT
        )
        val job = coroutineScope.launch {
            state = state.copy(isProcessing = true, errorMessage = null)
            operationProgress = OperationProgressState(
                isActive = true,
                stage = ProcessingStage.GENERATING_OUTPUT,
                toolId = "ibackup_converter",
                detail = "Converting ${state.mode.displayName}...",
                jobId = jobId
            )
            try {
                val result = withContext(Dispatchers.Default) {
                    ensureActive()
                    when (state.mode) {
                        ConversionMode.IBACKUP_TO_JSON -> {
                            IBackupAdvancedEngine.convertIbackupToJsonOrdered(
                                inputContent = state.rawInputContent,
                                sourceFileName = state.sourceFileName,
                                formatStyle = formatStyle
                            )
                        }
                        ConversionMode.JSON_TO_IBACKUP -> {
                            val backupName = state.inputBackupName.trim().ifEmpty {
                                state.sourceFileName?.substringBeforeLast('.') ?: "My Backup"
                            }
                            val authorName = state.inputAuthor.trim().ifEmpty { "MetaTools User" }
                            val version = state.inputVersion.trim().ifEmpty { "1" }
                            val changelog = state.inputChangelog.trim()

                            val backupId = state.inputBackupId.toLongOrNull() ?: IBackupConverterEngine.generateRandomId()
                            val authorId = state.inputAuthorId.toLongOrNull() ?: 0L

                            val info = IBackupInfo(
                                id = backupId,
                                releaseId = IBackupConverterEngine.generateReleaseId(),
                                name = backupName,
                                author = authorName,
                                authorId = authorId,
                                version = version,
                                releaseDate = IBackupConverterEngine.generateUtcTimestamp(),
                                changelog = changelog
                            )

                            IBackupAdvancedEngine.convertJsonToIbackupOrdered(
                                inputContent = state.rawInputContent,
                                info = info,
                                formatStyle = formatStyle,
                                preserveExtraRootProperties = true
                            )
                        }
                        ConversionMode.JSON_TO_INSTAAIR_JSON -> {
                            IBackupAdvancedEngine.convertJsonToInstaAirOrdered(
                                inputContent = state.rawInputContent,
                                sourceFileName = state.sourceFileName,
                                formatStyle = formatStyle,
                                hostVersion = state.inputVersion.trim()
                            )
                        }
                    }
                }

                if (result.isSuccess) {
                    val (output, preview, suggestedName) = result.getOrThrow()
                    PerformanceDiagnosticsManager.updateJobStage(jobId, ProcessingStage.VALIDATING_BACKUP)
                    operationProgress = operationProgress?.copy(
                        stage = ProcessingStage.VALIDATING_BACKUP,
                        detail = "Computing checksums & pre-save verification..."
                    )
                    val verification = withContext(Dispatchers.Default) {
                        ensureActive()
                        IBackupAdvancedEngine.verifyConversion(state.rawInputContent, output)
                    }
                    val diff = withContext(Dispatchers.Default) {
                        ensureActive()
                        IBackupAdvancedEngine.comparePayloads(state.rawInputContent, output)
                    }
                    verificationResult = verification
                    comparisonResult = diff
                    state = state.copy(
                        isProcessing = false,
                        convertedOutput = output,
                        preview = preview,
                        suggestedFileName = suggestedName,
                        errorMessage = null
                    )

                    withContext(Dispatchers.IO) {
                        val rec = IBackupHistoryRecord(
                            id = UUID.randomUUID().toString(),
                            timestamp = System.currentTimeMillis(),
                            sourceFileName = state.sourceFileName ?: "pasted_input",
                            suggestedOutputName = suggestedName,
                            mode = state.mode,
                            universalCount = preview.totalUniversalFlags,
                            subFlagCount = preview.totalSubFlagEntries,
                            inputSha256Short = verification.inputSha256.take(12),
                            outputSha256Short = verification.outputSha256.take(12),
                            validationPassed = verification.countsMatchExactly
                        )
                        IBackupAdvancedEngine.recordConversionHistory(context, rec)
                        historyRecords = IBackupAdvancedEngine.loadConversionHistory(context)

                        val session = IBackupRecoverySession(
                            mode = state.mode,
                            sourceFileName = state.sourceFileName,
                            rawInputContent = state.rawInputContent,
                            convertedOutput = output,
                            inputBackupName = state.inputBackupName,
                            inputAuthor = state.inputAuthor,
                            inputVersion = state.inputVersion,
                            inputChangelog = state.inputChangelog,
                            inputBackupId = state.inputBackupId,
                            inputAuthorId = state.inputAuthorId,
                            savedAt = System.currentTimeMillis()
                        )
                        IBackupAdvancedEngine.saveRecoverySession(context, session)
                        recoverySession = session

                        MetaToolsSharedUtils.recordOperation(
                            context,
                            RecentOperationEntry(
                                toolId = "ibackup_converter",
                                title = "${state.mode.displayName}: ${state.sourceFileName ?: "Backup"}",
                                detail = "${preview.totalUniversalFlags} universal • ${preview.totalSubFlagEntries} entries",
                                success = true
                            )
                        )
                        recentOps = MetaToolsSharedUtils.getRecentOperations(context, "ibackup_converter")
                    }
                    PerformanceDiagnosticsManager.finishJob(jobId, success = true)
                    operationProgress = null
                } else {
                    val errMsg = result.exceptionOrNull()?.message ?: "Conversion failed"
                    state = state.copy(
                        isProcessing = false,
                        errorMessage = errMsg
                    )
                    PerformanceDiagnosticsManager.finishJob(jobId, success = false)
                    operationProgress = OperationProgressState(
                        isActive = false,
                        stage = ProcessingStage.FAILED,
                        toolId = "ibackup_converter",
                        errorMessage = errMsg,
                        canRetry = true
                    )
                    withContext(Dispatchers.IO) {
                        MetaToolsSharedUtils.recordOperation(
                            context,
                            RecentOperationEntry(
                                toolId = "ibackup_converter",
                                title = "${state.mode.displayName} Failed",
                                detail = errMsg,
                                success = false
                            )
                        )
                        recentOps = MetaToolsSharedUtils.getRecentOperations(context, "ibackup_converter")
                    }
                }
            } catch (_: CancellationException) {
                PerformanceDiagnosticsManager.finishJob(jobId, success = false, cancelled = true)
                state = state.copy(isProcessing = false)
            } catch (t: Throwable) {
                val errMsg = t.message ?: "Conversion error"
                PerformanceDiagnosticsManager.recordFailure("ibackup_converter", ProcessingStage.GENERATING_OUTPUT, t)
                PerformanceDiagnosticsManager.finishJob(jobId, success = false)
                state = state.copy(isProcessing = false, errorMessage = errMsg)
                operationProgress = OperationProgressState(
                    isActive = false,
                    stage = ProcessingStage.FAILED,
                    toolId = "ibackup_converter",
                    errorMessage = errMsg,
                    canRetry = true
                )
            }
        }
        PerformanceDiagnosticsManager.attachJobHandle(jobId, job)
        activeJob = job
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (hasPhoto) Color.Transparent else theme.background)
            .verticalScroll(scrollState)
            .padding(horizontal = theme.screenHorizontalPadding, vertical = theme.screenVerticalPadding),
        verticalArrangement = Arrangement.spacedBy(theme.sectionSpacing)
    ) {
        // Top Header with Back button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(theme.cardContainerColor())
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(24.dp))
                    .testTag("button_back_to_tools")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to Tools",
                    tint = theme.textPrimary
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column {
                Text(
                    text = "Backup Converter",
                    color = theme.textPrimary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(20f),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Convert between JSON, iBackup, and InstaAir (JSON)",
                    color = theme.textSecondary,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(12f)
                )
            }
        }

        // Sub-Tabs Navigation
        ToolSubTabStrip(
            tabs = listOf(
                ToolSubTabItem(
                    key = IBackupSubTab.SINGLE,
                    label = "Single Convert",
                    testTag = "subtab_ibackup_single"
                ),
                ToolSubTabItem(
                    key = IBackupSubTab.BATCH,
                    label = "Batch Queue",
                    badge = if (batchQueue.isNotEmpty()) "${batchQueue.size}" else null,
                    accent = theme.infoColor,
                    testTag = "subtab_ibackup_batch"
                ),
                ToolSubTabItem(
                    key = IBackupSubTab.VALIDATE_DIFF,
                    label = "Validate & Diff",
                    badge = validationReport?.let { if (it.isValidForConversion) "OK" else "!" },
                    accent = theme.warningColor,
                    testTag = "subtab_ibackup_diff"
                ),
                ToolSubTabItem(
                    key = IBackupSubTab.PRESETS_HISTORY,
                    label = "Presets & History",
                    badge = if (historyRecords.isNotEmpty()) "${historyRecords.size}" else null,
                    testTag = "subtab_ibackup_presets"
                )
            ),
            selectedTab = activeSubTab,
            onSelectTab = { activeSubTab = it }
        )

        operationProgress?.let { progress ->
            OperationProgressBanner(
                state = progress,
                onCancel = { cancelActiveJob() },
                onDismiss = { operationProgress = null },
                onRetry = if (progress.canRetry) { { triggerConversion() } } else null,
                testTag = "ibackup_operation_progress_banner"
            )
        }

        when (activeSubTab) {
            IBackupSubTab.SINGLE -> {
                // Interrupted Session Recovery Banner (when fresh)
                if (recoverySession != null && state.rawInputContent.isBlank()) {
                    ValidationNoticeBanner(
                        title = "Previous Converter Draft Available",
                        message = "Restore '${recoverySession!!.sourceFileName ?: recoverySession!!.inputBackupName}' (${recoverySession!!.mode.displayName}).",
                        tone = BannerTone.INFO,
                        actionLabel = "Restore Draft",
                        onAction = {
                            val s = recoverySession!!
                            state = state.copy(
                                mode = s.mode,
                                sourceFileName = s.sourceFileName,
                                rawInputContent = s.rawInputContent,
                                convertedOutput = s.convertedOutput,
                                inputBackupName = s.inputBackupName,
                                inputAuthor = s.inputAuthor,
                                inputVersion = s.inputVersion,
                                inputChangelog = s.inputChangelog,
                                inputBackupId = s.inputBackupId,
                                inputAuthorId = s.inputAuthorId
                            )
                            Toast.makeText(context, "Restored previous draft", Toast.LENGTH_SHORT).show()
                        },
                        onDismiss = {
                            IBackupAdvancedEngine.clearRecoverySession(context)
                            recoverySession = null
                        },
                        testTag = "ibackup_single_recovery_banner"
                    )
                }

                // Section Title: Conversion Mode
                Text(
                    text = "SELECT CONVERSION DIRECTION",
                    color = theme.accent,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )

                // Exactly 3 Supported Conversion Options
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ModeSelectionCard(
                            title = "JSON to iBackup",
                            description = "Wrap normal JSON backup into a complete .ibackup with metadata",
                            icon = Icons.Default.FileUpload,
                            isSelected = state.mode == ConversionMode.JSON_TO_IBACKUP,
                            onClick = {
                                if (state.mode != ConversionMode.JSON_TO_IBACKUP) {
                                    state = state.copy(
                                        mode = ConversionMode.JSON_TO_IBACKUP,
                                        convertedOutput = null,
                                        preview = null,
                                        errorMessage = null
                                    )
                                    verificationResult = null
                                }
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "card_mode_json_to_ibackup"
                        )

                        ModeSelectionCard(
                            title = "iBackup to JSON",
                            description = "Extract pure backup object from Instagram .ibackup file",
                            icon = Icons.Default.FileDownload,
                            isSelected = state.mode == ConversionMode.IBACKUP_TO_JSON,
                            onClick = {
                                if (state.mode != ConversionMode.IBACKUP_TO_JSON) {
                                    state = state.copy(
                                        mode = ConversionMode.IBACKUP_TO_JSON,
                                        convertedOutput = null,
                                        preview = null,
                                        errorMessage = null
                                    )
                                    verificationResult = null
                                }
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "card_mode_ibackup_to_json"
                        )
                    }

                    ModeSelectionCard(
                        title = "JSON to InstaAir (JSON)",
                        description = "Convert standard or iBackup JSON into InstaAir-overrides JSON with computed schema metadata",
                        icon = Icons.Default.Transform,
                        isSelected = state.mode == ConversionMode.JSON_TO_INSTAAIR_JSON,
                        onClick = {
                            if (state.mode != ConversionMode.JSON_TO_INSTAAIR_JSON) {
                                state = state.copy(
                                    mode = ConversionMode.JSON_TO_INSTAAIR_JSON,
                                    convertedOutput = null,
                                    preview = null,
                                    errorMessage = null
                                )
                                verificationResult = null
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "card_mode_json_to_instaair"
                    )
                }

                // Error Banner (if any)
                if (state.errorMessage != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(theme.errorContainer)
                            .border(1.dp, theme.errorColor.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = theme.errorColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = state.errorMessage ?: "",
                            color = theme.errorContent,
                            fontFamily = theme.fontBody,
                            fontSize = theme.scaledSp(13f)
                        )
                    }
                }

                // Section: File Import & Source
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(theme.cardRadius))
                        .background(theme.cardContainerColor())
                        .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                        .padding(theme.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (state.mode == ConversionMode.IBACKUP_TO_JSON) "Source iBackup File" else "Source JSON File",
                                color = theme.textPrimary,
                                fontFamily = theme.fontHeading,
                                fontSize = theme.scaledSp(14f),
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (state.mode == ConversionMode.IBACKUP_TO_JSON) {
                                    "Select .ibackup or .json from device storage"
                                } else {
                                    "Select standalone JSON backup file"
                                },
                                color = theme.textSecondary,
                                fontFamily = theme.fontBody,
                                fontSize = theme.scaledSp(12f)
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Button(
                            onClick = {
                                importLauncher.launch(arrayOf("*/*", "application/json", "text/*"))
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = theme.accentContainer,
                                contentColor = theme.accent
                            ),
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag(if (state.mode == ConversionMode.IBACKUP_TO_JSON) "button_import_ibackup" else "button_import_json")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FolderOpen,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (state.sourceFileName != null) "Change File" else "Import File",
                                fontFamily = theme.fontButton,
                                fontSize = theme.scaledSp(12f),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Loaded file badge
                    if (state.sourceFileName != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(theme.cardHover)
                                .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = null,
                                tint = theme.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = state.sourceFileName ?: "",
                                color = theme.textPrimary,
                                fontSize = theme.scaledSp(12f),
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                text = MetaToolsSharedUtils.formatBytes(
                                    if (loadedInputByteSize > 0L) loadedInputByteSize else state.rawInputContent.length.toLong()
                                ),
                                color = theme.textTertiary,
                                fontFamily = theme.fontBody,
                                fontSize = theme.scaledSp(11f)
                            )
                        }
                    }

                    // Mode 2 specific: Metadata Input Fields
                    if (state.mode == ConversionMode.JSON_TO_IBACKUP) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "METADATA CONFIGURATION",
                            color = theme.accent,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(11f),
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )

                        OutlinedTextField(
                            value = state.inputBackupName,
                            onValueChange = { state = state.copy(inputBackupName = it) },
                            label = { Text("Backup Name *", fontSize = theme.scaledSp(12f)) },
                            placeholder = { Text("e.g. MetaConfig Snapshot", color = theme.textTertiary) },
                            singleLine = true,
                            shape = RoundedCornerShape(theme.searchRadius),
                            colors = theme.outlinedFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_backup_name")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = state.inputAuthor,
                                onValueChange = { state = state.copy(inputAuthor = it) },
                                label = { Text("Author Name *", fontSize = theme.scaledSp(12f)) },
                                placeholder = { Text("e.g. MetaTools", color = theme.textTertiary) },
                                singleLine = true,
                                shape = RoundedCornerShape(theme.searchRadius),
                                colors = theme.outlinedFieldColors(),
                                modifier = Modifier
                                    .weight(1.2f)
                                    .testTag("input_author_name")
                            )

                            OutlinedTextField(
                                value = state.inputVersion,
                                onValueChange = { state = state.copy(inputVersion = it) },
                                label = { Text("Version", fontSize = theme.scaledSp(12f)) },
                                placeholder = { Text("1", color = theme.textTertiary) },
                                singleLine = true,
                                shape = RoundedCornerShape(theme.searchRadius),
                                colors = theme.outlinedFieldColors(),
                                modifier = Modifier
                                    .weight(0.8f)
                                    .testTag("input_backup_version")
                            )
                        }

                        OutlinedTextField(
                            value = state.inputChangelog,
                            onValueChange = { state = state.copy(inputChangelog = it) },
                            label = { Text("Changelog (Optional)", fontSize = theme.scaledSp(12f)) },
                            placeholder = { Text("Describe updates in this backup...", color = theme.textTertiary) },
                            maxLines = 3,
                            shape = RoundedCornerShape(theme.searchRadius),
                            colors = theme.outlinedFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_changelog")
                        )

                        // Advanced Fields Toggle
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showAdvancedMetadata = !showAdvancedMetadata }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Advanced Identifiers (Auto-generated if empty)",
                                color = theme.textSecondary,
                                fontFamily = theme.fontBody,
                                fontSize = theme.scaledSp(12f)
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Icon(
                                imageVector = if (showAdvancedMetadata) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = "Toggle advanced fields",
                                tint = theme.textTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        if (showAdvancedMetadata) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = state.inputBackupId,
                                    onValueChange = { state = state.copy(inputBackupId = it.filter { ch -> ch.isDigit() }) },
                                    label = { Text("Backup ID", fontSize = theme.scaledSp(12f)) },
                                    placeholder = { Text("Auto ID", color = theme.textTertiary) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(theme.searchRadius),
                                    colors = theme.outlinedFieldColors(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("input_backup_id")
                                )

                                OutlinedTextField(
                                    value = state.inputAuthorId,
                                    onValueChange = { state = state.copy(inputAuthorId = it.filter { ch -> ch.isDigit() }) },
                                    label = { Text("Author ID", fontSize = theme.scaledSp(12f)) },
                                    placeholder = { Text("0", color = theme.textTertiary) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(theme.searchRadius),
                                    colors = theme.outlinedFieldColors(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("input_author_id")
                                )
                            }
                        }
                    }

                    // Convert Button
                    Button(
                        onClick = { triggerConversion() },
                        enabled = !state.isProcessing && state.rawInputContent.isNotBlank(),
                        colors = theme.primaryButtonColors(),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag(if (state.mode == ConversionMode.IBACKUP_TO_JSON) "button_convert_to_json" else "button_convert_to_ibackup")
                    ) {
                        if (state.isProcessing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = theme.onAccent,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Converting...", fontFamily = theme.fontButton, fontWeight = FontWeight.Bold)
                        } else {
                            Icon(
                                imageVector = Icons.Default.Transform,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when (state.mode) {
                                    ConversionMode.IBACKUP_TO_JSON -> "Extract & Convert to JSON"
                                    ConversionMode.JSON_TO_IBACKUP -> "Package into .ibackup"
                                    ConversionMode.JSON_TO_INSTAAIR_JSON -> "Convert to InstaAir (JSON)"
                                },
                                fontFamily = theme.fontButton,
                                fontWeight = FontWeight.Bold,
                                fontSize = theme.scaledSp(14f)
                            )
                        }
                    }
                }

                // Live Structure & Manifest Detection Card
                IBackupValidationAndStructureCard(
                    analysis = structureAnalysis,
                    validation = validationReport,
                    extractedInfo = extractedInfo,
                    onSwitchToRecommendedMode = { recMode ->
                        state = state.copy(mode = recMode, convertedOutput = null, preview = null, errorMessage = null)
                    },
                    onIncrementVersion = {
                        val nextVer = IBackupAdvancedEngine.incrementVersionString(state.inputVersion)
                        state = state.copy(inputVersion = nextVer)
                        Toast.makeText(context, "Version bumped to $nextVer", Toast.LENGTH_SHORT).show()
                    }
                )

                // Section: Conversion Preview Card
                AnimatedVisibility(visible = state.preview != null && state.convertedOutput != null) {
                    state.preview?.let { preview ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(theme.cardRadius))
                                .background(theme.cardContainerColor())
                                .border(theme.cardBorderWidth, theme.accentBorder, RoundedCornerShape(theme.cardRadius))
                                .padding(theme.cardPadding),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Header with badge
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = theme.accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Conversion Preview",
                                        color = theme.textPrimary,
                                        fontFamily = theme.fontHeading,
                                        fontSize = theme.scaledSp(16f),
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(theme.accentContainer)
                                        .border(1.dp, theme.accentBorder, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (preview.mode == ConversionMode.IBACKUP_TO_JSON) "iBackup → JSON" else "JSON → iBackup",
                                        color = theme.accent,
                                        fontFamily = theme.fontBody,
                                        fontSize = theme.scaledSp(11f),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Backup Name Display
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(theme.cardHover)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Backup Name: ", color = theme.textSecondary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(13f))
                                Text(preview.backupName, color = theme.textPrimary, fontFamily = theme.fontHeading, fontSize = theme.scaledSp(13f), fontWeight = FontWeight.Bold)
                            }

                            // 3 Metric Dashboard Cards
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StatCard(
                                    label = "Universal Flags",
                                    value = preview.totalUniversalFlags.toString(),
                                    accentColor = theme.accent,
                                    modifier = Modifier.weight(1f)
                                )
                                StatCard(
                                    label = "Sub-Flag Entries",
                                    value = preview.totalSubFlagEntries.toString(),
                                    accentColor = theme.infoColor,
                                    modifier = Modifier.weight(1f)
                                )
                                StatCard(
                                    label = "Total Entries",
                                    value = preview.totalBackupEntries.toString(),
                                    accentColor = theme.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (preview.author.isNotBlank() || preview.releaseVersion.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    if (preview.author.isNotBlank()) {
                                        Text("Author: ${preview.author}", color = theme.textSecondary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(11f))
                                    }
                                    if (preview.releaseVersion.isNotBlank()) {
                                        Text("Version: ${preview.releaseVersion}", color = theme.textSecondary, fontFamily = theme.fontBody, fontSize = theme.scaledSp(11f))
                                    }
                                }
                            }

                            if (preview.changelog.isNotBlank()) {
                                Text(
                                    text = "Changelog: ${preview.changelog}",
                                    color = theme.textTertiary,
                                    fontFamily = theme.fontBody,
                                    fontSize = theme.scaledSp(11f),
                                    maxLines = 2
                                )
                            }

                            // Verification indicator
                            verificationResult?.let { ver ->
                                ValidationNoticeBanner(
                                    title = if (ver.countsMatchExactly && ver.emptyArraysPreserved && ver.qeOverridesPreserved) {
                                        "Pre-Save Verification Passed"
                                    } else {
                                        "Pre-Save Checksum & Warnings"
                                    },
                                    message = "SHA-256 Out: ${ver.outputSha256.take(16)}… • Empty arrays: ${ver.emptyArraysPreserved} • QE overrides: ${ver.qeOverridesPreserved}",
                                    tone = if (ver.warnings.isEmpty()) BannerTone.SUCCESS else BannerTone.WARNING,
                                    actionLabel = "Open Diff & Checksums",
                                    onAction = { activeSubTab = IBackupSubTab.VALIDATE_DIFF }
                                )
                            }

                            // Action Buttons: Export, Copy, Share
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { exportLauncher.launch(state.suggestedFileName) },
                                    colors = theme.primaryButtonColors(),
                                    shape = RoundedCornerShape(theme.buttonRadius),
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .heightIn(min = 48.dp)
                                        .testTag("button_export_file")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FileDownload,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Export ${if (state.mode == ConversionMode.IBACKUP_TO_JSON) ".json" else ".ibackup"}",
                                        fontFamily = theme.fontButton,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = theme.scaledSp(13f)
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        copyToClipboard(state.convertedOutput ?: "", "Copied converted output to clipboard")
                                    },
                                    shape = RoundedCornerShape(theme.buttonRadius),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.textPrimary),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("button_copy_output")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Copy", fontFamily = theme.fontButton, fontSize = theme.scaledSp(12f))
                                }

                                OutlinedButton(
                                    onClick = {
                                        shareText(state.convertedOutput ?: "", "Share Converted File")
                                    },
                                    shape = RoundedCornerShape(theme.buttonRadius),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.textPrimary),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("button_share_output")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Share", fontFamily = theme.fontButton, fontSize = theme.scaledSp(12f))
                                }
                            }

                            // Inspect Raw Output Accordion
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showRawOutputPreview = !showRawOutputPreview }
                                    .padding(top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (showRawOutputPreview) "Hide JSON payload" else "Inspect formatted payload snippet",
                                    color = theme.infoColor,
                                    fontFamily = theme.fontBody,
                                    fontSize = theme.scaledSp(12f)
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                Icon(
                                    imageVector = if (showRawOutputPreview) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = if (showRawOutputPreview) "Collapse payload" else "Expand payload",
                                    tint = theme.infoColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            if (showRawOutputPreview) {
                                val snippet = (state.convertedOutput ?: "").take(2500)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 240.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(theme.inputBackground)
                                        .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        text = if (snippet.length < (state.convertedOutput?.length ?: 0)) "$snippet\n\n... (truncated preview)" else snippet,
                                        color = theme.textSecondary,
                                        fontSize = theme.scaledSp(11f),
                                        fontFamily = FontFamily.Monospace,
                                        lineHeight = 15.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            IBackupSubTab.BATCH -> {
                IBackupBatchQueueCard(
                    queue = batchQueue,
                    isBatchRunning = isBatchRunning,
                    isPaused = isBatchPaused,
                    onAddFiles = {
                        batchAddFilesLauncher.launch(arrayOf("*/*", "application/json", "text/*"))
                    },
                    onToggleItemDirection = { itemId ->
                        batchQueue = batchQueue.map { item ->
                            if (item.id == itemId) {
                                val nextDir = if (item.direction == ConversionMode.IBACKUP_TO_JSON) {
                                    ConversionMode.JSON_TO_IBACKUP
                                } else {
                                    ConversionMode.IBACKUP_TO_JSON
                                }
                                item.copy(direction = nextDir, status = BatchItemStatus.QUEUED, outputContent = null)
                            } else item
                        }
                    },
                    onMoveItem = { idx, delta ->
                        batchQueue = IBackupAdvancedEngine.moveBatchItem(batchQueue, idx, idx + delta)
                    },
                    onRemoveItem = { itemId ->
                        batchQueue = batchQueue.filterNot { it.id == itemId }
                    },
                    onStartBatch = { retryFailedOnly ->
                        if (batchQueue.isEmpty() || isBatchRunning) return@IBackupBatchQueueCard
                        coroutineScope.launch {
                            batchControlSignal.reset()
                            isBatchRunning = true
                            val resultList = withContext(Dispatchers.IO) {
                                IBackupAdvancedEngine.processBatchQueue(
                                    items = batchQueue,
                                    baseInfo = draftInfo,
                                    formatStyle = formatStyle,
                                    controlSignal = batchControlSignal,
                                    onlyFailedOrPending = retryFailedOnly,
                                    onItemUpdated = { updated ->
                                        coroutineScope.launch(Dispatchers.Main) {
                                            batchQueue = batchQueue.map { if (it.id == updated.id) updated else it }
                                        }
                                    }
                                )
                            }
                            batchQueue = resultList
                            isBatchRunning = false
                            val okCount = resultList.count { it.status == BatchItemStatus.COMPLETED }
                            Toast.makeText(context, "Batch finished: $okCount/${resultList.size} converted", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onPauseResume = {
                        if (isBatchPaused) batchControlSignal.resume() else batchControlSignal.pause()
                    },
                    onCancelBatch = {
                        batchControlSignal.cancel()
                    },
                    onSaveOutputItem = { item ->
                        pendingBatchSaveItem = item
                        val targetName = item.suggestedOutputName ?: "${item.fileName.substringBeforeLast('.')}.converted.json"
                        batchSaveItemLauncher.launch(targetName)
                    },
                    onExportBatchSummary = {
                        quickModalTitle = "Batch Conversion Summary"
                        quickModalContent = IBackupAdvancedEngine.generateBatchSummaryReport(batchQueue)
                        quickModalSuggestedName = "ibackup_batch_summary.txt"
                    }
                )
            }

            IBackupSubTab.VALIDATE_DIFF -> {
                if (structureAnalysis == null && verificationResult == null && comparisonResult == null) {
                    ToolEmptyStateCard(
                        icon = Icons.Default.CompareArrows,
                        title = "No Backup Loaded Yet",
                        subtitle = "Import an .ibackup or JSON file in Single Convert to inspect manifest metadata, duplicate JSON keys, pre-save checksums, and side-by-side diffs.",
                        actionLabel = "Go to Single Convert",
                        onAction = { activeSubTab = IBackupSubTab.SINGLE },
                        testTag = "ibackup_diff_empty"
                    )
                } else {
                    IBackupValidationAndStructureCard(
                        analysis = structureAnalysis,
                        validation = validationReport,
                        extractedInfo = extractedInfo,
                        onSwitchToRecommendedMode = { recMode ->
                            state = state.copy(mode = recMode, convertedOutput = null, preview = null)
                            activeSubTab = IBackupSubTab.SINGLE
                        },
                        onIncrementVersion = {
                            val nextVer = IBackupAdvancedEngine.incrementVersionString(state.inputVersion)
                            state = state.copy(inputVersion = nextVer)
                            Toast.makeText(context, "Version bumped to $nextVer", Toast.LENGTH_SHORT).show()
                        }
                    )

                    IBackupVerificationAndDiffCard(
                        verification = verificationResult,
                        comparison = comparisonResult,
                        onPickCompareFile = {
                            compareFileLauncher.launch(arrayOf("*/*", "application/json", "text/*"))
                        },
                        onCompareBeforeAfter = {
                            val right = state.convertedOutput
                            if (state.rawInputContent.isBlank() || right.isNullOrBlank()) {
                                Toast.makeText(context, "Convert a file first to inspect Before vs After", Toast.LENGTH_SHORT).show()
                            } else {
                                comparisonResult = IBackupAdvancedEngine.comparePayloads(state.rawInputContent, right)
                            }
                        },
                        onCopyChecksums = {
                            val ver = verificationResult
                            if (ver != null) {
                                copyToClipboard(
                                    "Input SHA-256: ${ver.inputSha256}\nOutput SHA-256: ${ver.outputSha256}",
                                    "Copied SHA-256 checksums"
                                )
                            }
                        }
                    )
                }
            }

            IBackupSubTab.PRESETS_HISTORY -> {
                IBackupMetadataPresetsAndTemplatesCard(
                    presets = presets,
                    formatStyle = formatStyle,
                    onSelectFormatStyle = { style ->
                        formatStyle = style
                        val styleLabel = if (style == JsonFormatStyle.PRETTY) "Pretty JSON" else "Compact JSON"
                        Toast.makeText(context, "Formatting set to $styleLabel", Toast.LENGTH_SHORT).show()
                    },
                    onApplyPreset = { preset ->
                        state = state.copy(
                            mode = ConversionMode.JSON_TO_IBACKUP,
                            inputBackupName = preset.backupName,
                            inputAuthor = preset.author,
                            inputAuthorId = preset.authorId.toString(),
                            inputVersion = preset.version,
                            inputChangelog = preset.changelog
                        )
                        Toast.makeText(context, "Applied preset '${preset.presetName}'", Toast.LENGTH_SHORT).show()
                    },
                    onSaveCurrentAsPreset = { presetTitle ->
                        val newPreset = IBackupMetadataPreset(
                            id = UUID.randomUUID().toString(),
                            presetName = presetTitle,
                            backupName = state.inputBackupName.ifBlank { "MetaConfig Backup" },
                            author = state.inputAuthor.ifBlank { "MetaTools" },
                            authorId = state.inputAuthorId.toLongOrNull() ?: 100001L,
                            version = state.inputVersion.ifBlank { "1.0" },
                            changelog = state.inputChangelog
                        )
                        val updated = listOf(newPreset) + presets
                        presets = updated
                        IBackupAdvancedEngine.saveMetadataPresets(context, updated)
                        Toast.makeText(context, "Saved preset '$presetTitle'", Toast.LENGTH_SHORT).show()
                    },
                    onDeletePreset = { presetId ->
                        val updated = presets.filterNot { it.id == presetId }
                        presets = updated
                        IBackupAdvancedEngine.saveMetadataPresets(context, updated)
                    },
                    onExportPresetsJson = {
                        quickModalTitle = "Metadata Presets (JSON)"
                        quickModalContent = IBackupAdvancedEngine.exportPresetsJson(presets)
                        quickModalSuggestedName = "ibackup_presets.json"
                    },
                    onImportPresets = {
                        importPresetsLauncher.launch(arrayOf("application/json", "*/*"))
                    },
                    onApplyChangelogTemplate = { tplContent ->
                        state = state.copy(
                            mode = ConversionMode.JSON_TO_IBACKUP,
                            inputChangelog = tplContent
                        )
                        Toast.makeText(context, "Applied changelog template", Toast.LENGTH_SHORT).show()
                    }
                )

                IBackupHistoryCard(
                    history = historyRecords,
                    hasRecoverySession = recoverySession != null,
                    onRestoreSession = {
                        recoverySession?.let { s ->
                            state = state.copy(
                                mode = s.mode,
                                sourceFileName = s.sourceFileName,
                                rawInputContent = s.rawInputContent,
                                convertedOutput = s.convertedOutput,
                                inputBackupName = s.inputBackupName,
                                inputAuthor = s.inputAuthor,
                                inputVersion = s.inputVersion,
                                inputChangelog = s.inputChangelog,
                                inputBackupId = s.inputBackupId,
                                inputAuthorId = s.inputAuthorId
                            )
                            activeSubTab = IBackupSubTab.SINGLE
                            Toast.makeText(context, "Restored saved draft", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onDismissRecovery = {
                        IBackupAdvancedEngine.clearRecoverySession(context)
                        recoverySession = null
                    }
                )

                RecentActivityDrawerCard(
                    recentFiles = recentFiles,
                    recentOps = recentOps,
                    testTag = "ibackup_recent_activity"
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    if (quickModalTitle != null) {
        QuickTextExportModal(
            title = quickModalTitle!!,
            content = quickModalContent,
            onCopy = { copyToClipboard(quickModalContent, "Copied to clipboard") },
            onShare = { shareText(quickModalContent, quickModalTitle!!) },
            onSaveToDevice = { quickSaveModalLauncher.launch(quickModalSuggestedName) },
            onDismiss = { quickModalTitle = null }
        )
    }
}

@Composable
private fun ModeSelectionCard(
    title: String,
    description: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = ""
) {
    val theme = LocalMetaTheme.current
    Card(
        onClick = onClick,
        modifier = modifier
            .testTag(testTag)
            .border(
                width = theme.cardBorderWidth,
                color = if (isSelected) theme.accentBorder else theme.border,
                shape = RoundedCornerShape(theme.cardRadius)
            ),
        shape = RoundedCornerShape(theme.cardRadius),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) theme.accentContainer else theme.cardContainerColor()
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isSelected) theme.accent else theme.textSecondary,
                    modifier = Modifier.size(22.dp)
                )

                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(theme.accent)
                    )
                }
            }

            Text(
                text = title,
                color = if (isSelected) theme.textPrimary else theme.textSecondary,
                fontFamily = theme.fontHeading,
                fontSize = theme.scaledSp(13f),
                fontWeight = FontWeight.Bold
            )

            Text(
                text = description,
                color = theme.textTertiary,
                fontFamily = theme.fontBody,
                fontSize = theme.scaledSp(11f),
                lineHeight = 14.sp,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(theme.cardHover)
            .border(1.dp, theme.border, RoundedCornerShape(10.dp))
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = value,
            color = accentColor,
            fontFamily = theme.fontHeading,
            fontSize = theme.scaledSp(16f),
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = theme.textSecondary,
            fontFamily = theme.fontBody,
            fontSize = theme.scaledSp(10f),
            maxLines = 1
        )
    }
}
