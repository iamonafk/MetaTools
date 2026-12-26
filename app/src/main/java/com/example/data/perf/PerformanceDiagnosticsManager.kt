package com.example.data.perf

import android.content.Context
import android.os.Debug
import com.example.data.FlagsStudioEngine
import com.example.data.MappingIndex
import com.example.data.MappingMergeEngine
import com.example.data.MappingMergeStorage
import com.example.model.BackupProvenanceRecord
import com.example.model.FlagsModificationSource
import com.example.model.MergeConflictResolution
import com.example.model.MergeExecutionMode
import com.example.model.StudioImportMergeMode
import com.example.model.StudioImportScope
import com.example.model.SubFlag
import com.example.model.UniversalFlag
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

enum class ProcessingStage(val label: String) {
    IDLE("Idle"),
    READING_FILE("Reading File"),
    PARSING_JSON("Parsing JSON"),
    BUILDING_INDEX("Building Mapping Index"),
    RESOLVING_NAMES("Resolving Flag Names"),
    ANALYZING_ENTRIES("Analyzing Entries"),
    COMPARING_FILES("Comparing Files"),
    GENERATING_OUTPUT("Generating Output"),
    VALIDATING_BACKUP("Validating Backup"),
    SAVING_FILE("Saving File"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    CANCELLED("Cancelled")
}

data class OperationProgressState(
    val isActive: Boolean = false,
    val stage: ProcessingStage = ProcessingStage.IDLE,
    val toolId: String = "",
    val detail: String = "",
    val progress: Float? = null,
    val processedCount: Int = 0,
    val totalCount: Int = 0,
    val errorMessage: String? = null,
    val canRetry: Boolean = false,
    val isCancelled: Boolean = false,
    val jobId: String? = null
) {
    val stageLabel: String get() = stage.label
}

data class ActiveJobInfo(
    val jobId: String,
    val toolId: String,
    val title: String,
    val stage: ProcessingStage,
    val progress: Float? = null,
    val processedCount: Int = 0,
    val totalCount: Int = 0,
    val startedAt: Long = System.currentTimeMillis()
)

data class StageTimingRecord(
    val id: String = UUID.randomUUID().toString(),
    val toolId: String,
    val stage: ProcessingStage,
    val durationMs: Long,
    val itemCount: Int = 0,
    val byteSize: Long = 0L,
    val memoryDeltaBytes: Long = 0L,
    val success: Boolean = true,
    val timestamp: Long = System.currentTimeMillis()
)

data class DiagnosticErrorInfo(
    val toolId: String,
    val stage: ProcessingStage,
    val errorType: String,
    val message: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class StorageInventoryItem(
    val id: String,
    val label: String,
    val relativePath: String,
    val bytes: Long,
    val fileCount: Int,
    val canSafelyClear: Boolean
)

data class StorageInventoryReport(
    val totalManagedBytes: Long,
    val items: List<StorageInventoryItem>,
    val capturedAt: Long = System.currentTimeMillis()
)

data class QaCheckItem(
    val name: String,
    val passed: Boolean,
    val detail: String,
    val durationMs: Long
)

data class QaVerificationReport(
    val passedCount: Int,
    val totalCount: Int,
    val totalDurationMs: Long,
    val items: List<QaCheckItem>,
    val verifiedAt: Long = System.currentTimeMillis()
)

data class PerformanceSnapshot(
    val usedHeapBytes: Long = 0L,
    val maxHeapBytes: Long = 1L,
    val freeHeapBytes: Long = 0L,
    val nativeHeapBytes: Long = 0L,
    val peakMemoryBytes: Long = 0L,
    val lastLoadedFileSizeBytes: Long = 0L,
    val lastUniversalFlagCount: Int = 0,
    val lastSubFlagCount: Int = 0,
    val failedOperationsCount: Int = 0,
    val cancelledOperationsCount: Int = 0,
    val completedOperationsCount: Int = 0,
    val cacheHitCount: Int = 0,
    val cacheMissCount: Int = 0,
    val activeMappingSourceName: String = "",
    val activeMappingFingerprint: String = "",
    val activeJobs: List<ActiveJobInfo> = emptyList(),
    val recentTimings: List<StageTimingRecord> = emptyList(),
    val lastError: DiagnosticErrorInfo? = null,
    val capturedAt: Long = System.currentTimeMillis()
) {
    val usedHeapPercent: Float
        get() = if (maxHeapBytes > 0L) ((usedHeapBytes.toFloat() / maxHeapBytes.toFloat()) * 100f).coerceIn(0f, 100f) else 0f
}

/**
 * Application-wide performance telemetry, active job coordination, and cancellation registry.
 * Stores strictly non-sensitive metrics (durations, sizes, counts, memory, error classes) — never backup values or keys.
 */
object PerformanceDiagnosticsManager {

    private const val MAX_TIMING_RECORDS = 80

    private val peakMemoryBytes = AtomicLong(0L)
    private val lastFileSizeBytes = AtomicLong(0L)
    private val lastUniversalCount = AtomicInteger(0)
    private val lastSubCount = AtomicInteger(0)
    private val failedCount = AtomicInteger(0)
    private val cancelledCount = AtomicInteger(0)
    private val completedCount = AtomicInteger(0)
    private val cacheHits = AtomicInteger(0)
    private val cacheMisses = AtomicInteger(0)

    @Volatile
    private var activeSourceLabel: String = ""
    @Volatile
    private var activeFingerprint: String = ""
    @Volatile
    private var lastErrorInfo: DiagnosticErrorInfo? = null

    private val activeJobsMap = ConcurrentHashMap<String, ActiveJobInfo>()
    private val jobHandlesMap = ConcurrentHashMap<String, Job>()
    private val customCancelCallbacks = ConcurrentHashMap<String, () -> Unit>()
    private val timingsLock = Any()
    private val recentTimingsList = ArrayDeque<StageTimingRecord>(MAX_TIMING_RECORDS + 4)

    private val _snapshot = MutableStateFlow(captureSnapshotInternal())
    val snapshot: StateFlow<PerformanceSnapshot> = _snapshot.asStateFlow()

    fun sampleMemoryNow(): Long {
        val runtime = Runtime.getRuntime()
        val used = (runtime.totalMemory() - runtime.freeMemory()).coerceAtLeast(0L)
        while (true) {
            val prev = peakMemoryBytes.get()
            if (used <= prev || peakMemoryBytes.compareAndSet(prev, used)) break
        }
        return used
    }

    fun startJob(
        toolId: String,
        title: String,
        stage: ProcessingStage = ProcessingStage.READING_FILE,
        job: Job? = null,
        onCancel: (() -> Unit)? = null
    ): String {
        val jobId = "${toolId}_${UUID.randomUUID().toString().take(8)}"
        val info = ActiveJobInfo(
            jobId = jobId,
            toolId = toolId,
            title = title,
            stage = stage
        )
        activeJobsMap[jobId] = info
        if (job != null) jobHandlesMap[jobId] = job
        if (onCancel != null) customCancelCallbacks[jobId] = onCancel
        sampleMemoryNow()
        emitSnapshot()
        return jobId
    }

    fun attachJobHandle(jobId: String, job: Job) {
        if (activeJobsMap.containsKey(jobId)) {
            jobHandlesMap[jobId] = job
        }
    }

    fun updateJobStage(
        jobId: String,
        stage: ProcessingStage,
        processed: Int = 0,
        total: Int = 0,
        progress: Float? = if (total > 0) (processed.toFloat() / total.toFloat()).coerceIn(0f, 1f) else null
    ) {
        activeJobsMap.computeIfPresent(jobId) { _, prev ->
            prev.copy(
                stage = stage,
                processedCount = processed,
                totalCount = total,
                progress = progress
            )
        }
        sampleMemoryNow()
        emitSnapshot()
    }

    fun finishJob(
        jobId: String,
        success: Boolean = true,
        cancelled: Boolean = false
    ) {
        activeJobsMap.remove(jobId)
        jobHandlesMap.remove(jobId)
        customCancelCallbacks.remove(jobId)
        when {
            cancelled -> cancelledCount.incrementAndGet()
            success -> completedCount.incrementAndGet()
            else -> failedCount.incrementAndGet()
        }
        sampleMemoryNow()
        emitSnapshot()
    }

    fun cancelJob(jobId: String): Boolean {
        val handle = jobHandlesMap.remove(jobId)
        val callback = customCancelCallbacks.remove(jobId)
        val removed = activeJobsMap.remove(jobId)
        callback?.invoke()
        handle?.cancel(CancellationException("Cancelled from Performance Diagnostics"))
        if (removed != null || handle != null || callback != null) {
            cancelledCount.incrementAndGet()
            emitSnapshot()
            return true
        }
        return false
    }

    fun cancelAllJobs(): Int {
        val ids = activeJobsMap.keys.toList()
        var count = 0
        for (id in ids) {
            if (cancelJob(id)) count++
        }
        return count
    }

    inline fun <T> measureStage(
        toolId: String,
        stage: ProcessingStage,
        itemCountProvider: (T) -> Int = { 0 },
        byteSize: Long = 0L,
        block: () -> T
    ): T {
        val startMem = sampleMemoryNow()
        val startNs = System.nanoTime()
        return try {
            val result = block()
            val durationMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
            val endMem = sampleMemoryNow()
            recordTiming(
                toolId = toolId,
                stage = stage,
                durationMs = durationMs,
                itemCount = runCatching { itemCountProvider(result) }.getOrDefault(0),
                byteSize = byteSize,
                memoryDeltaBytes = (endMem - startMem),
                success = true
            )
            result
        } catch (ce: CancellationException) {
            val durationMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
            recordTiming(
                toolId = toolId,
                stage = ProcessingStage.CANCELLED,
                durationMs = durationMs,
                byteSize = byteSize,
                success = false
            )
            throw ce
        } catch (t: Throwable) {
            val durationMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
            recordTiming(
                toolId = toolId,
                stage = stage,
                durationMs = durationMs,
                byteSize = byteSize,
                success = false
            )
            recordFailure(toolId, stage, t)
            throw t
        }
    }

    fun recordTiming(
        toolId: String,
        stage: ProcessingStage,
        durationMs: Long,
        itemCount: Int = 0,
        byteSize: Long = 0L,
        memoryDeltaBytes: Long = 0L,
        success: Boolean = true
    ) {
        val record = StageTimingRecord(
            toolId = toolId,
            stage = stage,
            durationMs = durationMs,
            itemCount = itemCount,
            byteSize = byteSize,
            memoryDeltaBytes = memoryDeltaBytes,
            success = success
        )
        synchronized(timingsLock) {
            recentTimingsList.addFirst(record)
            while (recentTimingsList.size > MAX_TIMING_RECORDS) {
                recentTimingsList.removeLast()
            }
        }
        sampleMemoryNow()
        emitSnapshot()
    }

    fun recordFileMetrics(
        byteSize: Long,
        universalCount: Int,
        subFlagCount: Int
    ) {
        if (byteSize > 0L) lastFileSizeBytes.set(byteSize)
        if (universalCount >= 0) lastUniversalCount.set(universalCount)
        if (subFlagCount >= 0) lastSubCount.set(subFlagCount)
        sampleMemoryNow()
        emitSnapshot()
    }

    fun recordMappingContext(sourceName: String, fingerprint: String, cacheHit: Boolean) {
        activeSourceLabel = sanitizeSourceLabel(sourceName)
        activeFingerprint = fingerprint
        if (cacheHit) cacheHits.incrementAndGet() else cacheMisses.incrementAndGet()
        emitSnapshot()
    }

    fun recordCacheHit() {
        cacheHits.incrementAndGet()
        emitSnapshot()
    }

    fun recordCacheMiss() {
        cacheMisses.incrementAndGet()
        emitSnapshot()
    }

    fun recordFailure(toolId: String, stage: ProcessingStage, throwable: Throwable) {
        if (throwable is CancellationException) {
            cancelledCount.incrementAndGet()
            emitSnapshot()
            return
        }
        failedCount.incrementAndGet()
        lastErrorInfo = DiagnosticErrorInfo(
            toolId = toolId,
            stage = stage,
            errorType = throwable::class.java.simpleName.ifBlank { "Error" },
            message = sanitizeErrorMessage(throwable.message ?: "Unknown error")
        )
        emitSnapshot()
    }

    fun recordCompletedOperation() {
        completedCount.incrementAndGet()
        emitSnapshot()
    }

    fun refreshSnapshot(): PerformanceSnapshot {
        sampleMemoryNow()
        val snap = captureSnapshotInternal()
        _snapshot.value = snap
        return snap
    }

    fun resetMetrics() {
        synchronized(timingsLock) {
            recentTimingsList.clear()
        }
        failedCount.set(0)
        cancelledCount.set(0)
        completedCount.set(0)
        cacheHits.set(0)
        cacheMisses.set(0)
        lastErrorInfo = null
        peakMemoryBytes.set(0L)
        sampleMemoryNow()
        emitSnapshot()
    }

    private fun emitSnapshot() {
        _snapshot.value = captureSnapshotInternal()
    }

    private fun captureSnapshotInternal(): PerformanceSnapshot {
        val runtime = Runtime.getRuntime()
        val total = runtime.totalMemory()
        val free = runtime.freeMemory()
        val used = (total - free).coerceAtLeast(0L)
        val max = runtime.maxMemory().coerceAtLeast(1L)
        val nativeHeap = runCatching { Debug.getNativeHeapAllocatedSize() }.getOrDefault(0L)
        val timings = synchronized(timingsLock) { recentTimingsList.toList() }
        return PerformanceSnapshot(
            usedHeapBytes = used,
            maxHeapBytes = max,
            freeHeapBytes = (max - used).coerceAtLeast(0L),
            nativeHeapBytes = nativeHeap,
            peakMemoryBytes = maxOf(peakMemoryBytes.get(), used),
            lastLoadedFileSizeBytes = lastFileSizeBytes.get(),
            lastUniversalFlagCount = lastUniversalCount.get(),
            lastSubFlagCount = lastSubCount.get(),
            failedOperationsCount = failedCount.get(),
            cancelledOperationsCount = cancelledCount.get(),
            completedOperationsCount = completedCount.get(),
            cacheHitCount = cacheHits.get(),
            cacheMissCount = cacheMisses.get(),
            activeMappingSourceName = activeSourceLabel,
            activeMappingFingerprint = activeFingerprint,
            activeJobs = activeJobsMap.values.sortedByDescending { it.startedAt },
            recentTimings = timings,
            lastError = lastErrorInfo,
            capturedAt = System.currentTimeMillis()
        )
    }

    /**
     * Generates a sanitized performance diagnostic report safe to share/export.
     * Excludes any URIs, device paths, flag names, flag codes, or backup payload contents.
     */
    fun exportSanitizedReport(appVersion: String = "3.55.81"): String {
        val snap = refreshSnapshot()
        val df = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US)
        fun mb(bytes: Long): String = String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        return buildString {
            appendLine("=== MetaTools Performance Diagnostics Report ===")
            appendLine("Generated: ${df.format(Date(snap.capturedAt))}")
            appendLine("App Version: $appVersion")
            appendLine()
            appendLine("[Memory]")
            appendLine("Used Heap: ${mb(snap.usedHeapBytes)} / ${mb(snap.maxHeapBytes)} (${String.format(Locale.US, "%.1f", snap.usedHeapPercent)}%)")
            appendLine("Peak Heap: ${mb(snap.peakMemoryBytes)}")
            appendLine("Free Heap Headroom: ${mb(snap.freeHeapBytes)}")
            appendLine("Native Heap: ${mb(snap.nativeHeapBytes)}")
            appendLine()
            appendLine("[Dataset & Cache]")
            appendLine("Active Source: ${snap.activeMappingSourceName.ifBlank { "None" }}")
            appendLine("Mapping Fingerprint: ${snap.activeMappingFingerprint.ifBlank { "N/A" }}")
            appendLine("Last File Size: ${mb(snap.lastLoadedFileSizeBytes)} (${snap.lastLoadedFileSizeBytes} bytes)")
            appendLine("Last Universal Flags: ${snap.lastUniversalFlagCount}")
            appendLine("Last Sub-Flags: ${snap.lastSubFlagCount}")
            appendLine("Index Cache Hits / Misses: ${snap.cacheHitCount} / ${snap.cacheMissCount}")
            appendLine()
            appendLine("[Operations Summary]")
            appendLine("Completed: ${snap.completedOperationsCount}")
            appendLine("Failed: ${snap.failedOperationsCount}")
            appendLine("Cancelled: ${snap.cancelledOperationsCount}")
            appendLine("Active Background Jobs: ${snap.activeJobs.size}")
            snap.activeJobs.forEach { job ->
                appendLine("  - [${job.toolId}] ${job.stage.label} (${job.processedCount}/${job.totalCount})")
            }
            appendLine()
            if (snap.lastError != null) {
                appendLine("[Last Recorded Error]")
                appendLine("Time: ${df.format(Date(snap.lastError.timestamp))}")
                appendLine("Tool: ${snap.lastError.toolId} • Stage: ${snap.lastError.stage.label}")
                appendLine("Type: ${snap.lastError.errorType}")
                appendLine("Message: ${snap.lastError.message}")
                appendLine()
            }
            appendLine("[Recent Stage Timings (${snap.recentTimings.size})]")
            snap.recentTimings.take(40).forEach { t ->
                val status = if (t.success) "OK" else "ERR"
                val extra = buildString {
                    if (t.itemCount > 0) append(" items=${t.itemCount}")
                    if (t.byteSize > 0L) append(" bytes=${t.byteSize}")
                }
                appendLine("${df.format(Date(t.timestamp))} | $status | ${t.toolId} | ${t.stage.label} | ${t.durationMs}ms$extra")
            }
        }
    }

    fun computeStorageInventory(context: Context): StorageInventoryReport {
        fun dirStats(file: File): Pair<Long, Int> {
            if (!file.exists()) return 0L to 0
            if (file.isFile) return file.length() to 1
            var totalBytes = 0L
            var totalFiles = 0
            file.walkTopDown().filter { it.isFile }.forEach {
                totalBytes += it.length()
                totalFiles++
            }
            return totalBytes to totalFiles
        }

        val customFile = File(context.filesDir, "custom_mapping.json")
        val mergesDir = File(context.filesDir, "mapping_merges")
        val studioDir = File(context.filesDir, "flags_studio")
        val compareDir = File(context.filesDir, "compare_history")
        val cacheDir = context.cacheDir

        val items = listOf(
            dirStats(customFile).let {
                StorageInventoryItem("custom_mapping", "Active Custom / Merged Mapping", "files/custom_mapping.json", it.first, it.second, canSafelyClear = false)
            },
            dirStats(mergesDir).let {
                StorageInventoryItem("mapping_merges", "Merge Snapshots & Audit Log", "files/mapping_merges/", it.first, it.second, canSafelyClear = true)
            },
            dirStats(studioDir).let {
                StorageInventoryItem("flags_studio", "Flags Drafts & Backup Provenance", "files/flags_studio/", it.first, it.second, canSafelyClear = false)
            },
            dirStats(compareDir).let {
                StorageInventoryItem("compare_history", "Comparison History", "files/compare_history/", it.first, it.second, canSafelyClear = true)
            },
            dirStats(cacheDir).let {
                StorageInventoryItem("app_cache", "Temporary Share & Image Cache", "cache/", it.first, it.second, canSafelyClear = true)
            }
        )
        return StorageInventoryReport(
            totalManagedBytes = items.sumOf { it.bytes },
            items = items
        )
    }

    fun clearStorageBucket(context: Context, bucketId: String): Int {
        return when (bucketId) {
            "mapping_merges" -> MappingMergeStorage.deleteAllSnapshotsAndHistory(context)
            "compare_history" -> {
                var count = 0
                File(context.filesDir, "compare_history").listFiles()?.forEach { if (it.delete()) count++ }
                count
            }
            "app_cache" -> {
                var count = 0
                context.cacheDir.walkBottomUp().forEach { f ->
                    if (f != context.cacheDir && f.delete()) count++
                }
                count
            }
            else -> 0
        }
    }

    fun runSelfCheckVerification(context: Context, activeFlags: List<UniversalFlag>): QaVerificationReport {
        val totalStart = System.nanoTime()
        val checks = ArrayList<QaCheckItem>()

        // 1. Active Mapping Integrity
        run {
            val t0 = System.nanoTime()
            val ok = activeFlags.isNotEmpty() && activeFlags.all { it.code.isNotBlank() && it.name.isNotBlank() }
            val subCount = activeFlags.sumOf { it.subFlags.size }
            checks.add(
                QaCheckItem(
                    name = "Active Mapping Schema Integrity",
                    passed = ok,
                    detail = if (ok) "${activeFlags.size} universals / $subCount sub-flags valid" else "Mapping empty or malformed",
                    durationMs = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(0L)
                )
            )
        }

        // 2. Part A Merge Engine 3-Format + Idempotency Check
        run {
            val t0 = System.nanoTime()
            val base = listOf(
                UniversalFlag(
                    code = "100",
                    name = "base_flag",
                    subFlags = listOf(SubFlag("1", "enabled", "100", "base_flag", "Stories")),
                    category = "Stories",
                    originalEntry = "100:base_flag:1:enabled"
                )
            )
            val incomingText = """["100:base_flag:2:sub_two", "200:new_flag:1:enable"]"""
            val rep1 = MappingMergeEngine.analyzeMergeFromText(incomingText, "qa_check.json", base, "base.json", false)
            val (merged, stats) = MappingMergeEngine.applyMergeTransform(base, rep1, MergeExecutionMode.FULL_ADDITIVE, MergeConflictResolution.KEEP_BASE)
            val rep2 = MappingMergeEngine.analyzeMergeFromText(incomingText, "qa_check.json", merged, "merged.json", true)
            val ok = rep1.isValid && merged.size == 2 && stats.addedUniversals == 1 && stats.addedSubFlags == 2 &&
                rep2.newUniversalCount == 0 && rep2.newSubFlagCount == 0
            checks.add(
                QaCheckItem(
                    name = "Merge Engine Diff & Idempotency",
                    passed = ok,
                    detail = if (ok) "Added +1U/+2S; idempotent 2nd pass = 0 new" else "Diff or idempotency mismatch (U=${stats.addedUniversals}, S=${stats.addedSubFlags})",
                    durationMs = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(0L)
                )
            )
        }

        // 3. Part B Backup Provenance Strict Isolation Check
        run {
            val t0 = System.nanoTime()
            val sampleU = UniversalFlag(
                code = "500",
                name = "qa_backup_flag",
                subFlags = listOf(SubFlag("1", "enabled", "500", "qa_backup_flag", "Reels")),
                category = "Reels",
                originalEntry = "500:qa_backup_flag:1:enabled"
            )
            val idx = MappingIndex.build(
                flags = listOf(sampleU),
                sourceName = "qa_mapping",
                isCustom = false,
                fingerprint = "qa_fp"
            )
            val preview = FlagsStudioEngine.previewImportStream(
                inputStream = """{"qa_backup_flag":["1: :true"]}""".byteInputStream(),
                fileName = "qa_backup.json",
                mappingIndex = idx,
                currentBaseline = emptyMap(),
                currentWorkingEdits = emptyMap()
            )
            val merged = FlagsStudioEngine.mergeImportedConfiguration(
                preview = preview,
                mergeMode = StudioImportMergeMode.MERGE_COMPATIBLE,
                scope = StudioImportScope.ALL_ENTRIES,
                selectedCategory = null,
                selectedUniversalCodes = emptySet(),
                favoriteUniversalCodes = emptySet(),
                mappingIndex = idx,
                currentBaseline = emptyMap(),
                currentEdits = emptyMap()
            )
            val provU = mapOf(
                "500" to BackupProvenanceRecord(
                    key = "500",
                    universalCode = "500",
                    includedInBackup = true,
                    enabledByBackup = true,
                    lastModificationSource = FlagsModificationSource.BACKUP_IMPORT,
                    importSessionId = "qa_sess",
                    backupName = "qa_backup.json"
                )
            )
            val rv = FlagsStudioEngine.buildUniversalRuntimeView(
                flag = sampleU,
                baselineMap = merged.first,
                workingEdits = merged.second,
                favoriteUniversalCodes = emptySet(),
                favoriteSubKeys = emptySet(),
                pinnedCodes = emptySet(),
                favoriteLabels = emptyMap(),
                favoriteNotes = emptyMap(),
                categoryOverrides = emptyMap(),
                newFlagCodes = emptySet(),
                removedFlagCodes = emptySet(),
                updatedFlagCodes = emptySet(),
                newSubKeys = emptySet(),
                removedSubKeys = emptySet(),
                updatedSubKeys = emptySet(),
                universalProvenanceMap = provU
            )
            val ok = preview.isValid && preview.universalsToEnableCount == 1 && rv.hasBackupSourceBadge
            checks.add(
                QaCheckItem(
                    name = "Backup Provenance & Badge Isolation",
                    passed = ok,
                    detail = if (ok) "Backup-enabled flag shows BACKUP badge cleanly" else "Provenance view mismatch",
                    durationMs = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(0L)
                )
            )
        }

        // 4. Display Refresh Rate Telemetry Check
        run {
            val t0 = System.nanoTime()
            val disp = DisplayRefreshController.status.value
            val ok = disp.activeRefreshHz >= 59f && disp.supportedRatesHz.isNotEmpty()
            checks.add(
                QaCheckItem(
                    name = "Adaptive Refresh Rate Controller",
                    passed = ok,
                    detail = "Active ${disp.activeRefreshHz.toInt()}Hz (Max ${disp.maxSupportedHz.toInt()}Hz)",
                    durationMs = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(0L)
                )
            )
        }

        val totalMs = ((System.nanoTime() - totalStart) / 1_000_000L).coerceAtLeast(0L)
        return QaVerificationReport(
            passedCount = checks.count { it.passed },
            totalCount = checks.size,
            totalDurationMs = totalMs,
            items = checks
        )
    }

    private fun sanitizeSourceLabel(label: String): String {
        val base = label.substringAfterLast('/').substringAfterLast('\\')
        return if (base.startsWith("content:") || base.startsWith("file:")) "UserDocument" else base.take(48)
    }

    private fun sanitizeErrorMessage(msg: String): String {
        // Strip URIs or file paths so diagnostic reports remain privacy-safe
        return msg
            .replace(Regex("content://\\S+"), "<uri>")
            .replace(Regex("file://\\S+"), "<file>")
            .replace(Regex("/data/\\S+"), "<path>")
            .replace(Regex("/storage/\\S+"), "<storage_path>")
            .take(240)
    }
}
