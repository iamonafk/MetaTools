package com.example.ui.screens

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.MetaToolsSharedUtils
import com.example.ui.components.GlobalFileManagerSection
import com.example.data.perf.DisplayRefreshController
import com.example.data.perf.PerformanceDiagnosticsManager
import com.example.data.perf.QaVerificationReport
import com.example.data.perf.RefreshRatePreference
import com.example.data.perf.StorageInventoryReport
import com.example.ui.components.flags.QuickStudioChip
import com.example.ui.components.flags.StatusPill
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.MetaToolsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PerformanceDiagnosticsScreen(
    viewModel: MetaToolsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snapshot by PerformanceDiagnosticsManager.snapshot.collectAsStateWithLifecycle()
    val displayStatus by DisplayRefreshController.status.collectAsStateWithLifecycle()
    val allFlags by viewModel.flagsStudio.allFlags.collectAsStateWithLifecycle()
    var storageReport by remember { mutableStateOf<StorageInventoryReport?>(null) }
    var qaReport by remember { mutableStateOf<QaVerificationReport?>(null) }
    var isRunningQa by remember { mutableStateOf(false) }
    val theme = LocalMetaTheme.current

    BackHandler {
        onBack()
    }

    LaunchedEffect(Unit) {
        PerformanceDiagnosticsManager.refreshSnapshot()
        storageReport = withContext(Dispatchers.IO) {
            PerformanceDiagnosticsManager.computeStorageInventory(context)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("performance_diagnostics_screen"),
        contentPadding = PaddingValues(
            horizontal = theme.screenHorizontalPadding,
            vertical = theme.screenVerticalPadding
        ),
        verticalArrangement = Arrangement.spacedBy(theme.sectionSpacing)
    ) {
        item(key = "diag_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("button_diagnostics_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = theme.textPrimary
                        )
                    }
                    Column {
                        Text(
                            text = "Performance Diagnostics",
                            color = theme.textPrimary,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(18f),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Developer telemetry, memory headroom, cache & jobs",
                            color = theme.textSecondary,
                            fontFamily = theme.fontBody,
                            fontSize = theme.scaledSp(11.5f)
                        )
                    }
                }

                IconButton(
                    onClick = { PerformanceDiagnosticsManager.refreshSnapshot() },
                    modifier = Modifier.testTag("button_diagnostics_refresh")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh metrics",
                        tint = theme.accent
                    )
                }
            }
        }

        // Action Bar
        item(key = "diag_actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val report = PerformanceDiagnosticsManager.exportSanitizedReport()
                        viewModel.shareText(report, "MetaTools Performance Diagnostics")
                    },
                    colors = theme.primaryButtonColors(),
                    shape = RoundedCornerShape(theme.buttonRadius),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("button_diagnostics_export_report")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export Sanitized Report", fontFamily = theme.fontButton, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = { viewModel.clearRoomCacheAndMetrics() },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.warningColor),
                    shape = RoundedCornerShape(theme.buttonRadius),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("button_diagnostics_clear_cache")
                ) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Clear Cache & Metrics", fontFamily = theme.fontButton, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.Bold)
                }
            }
        }

        // Memory Telemetry Card
        item(key = "diag_memory") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
                colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
                shape = RoundedCornerShape(theme.cardRadius)
            ) {
                Column(
                    modifier = Modifier.padding(theme.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "MEMORY TELEMETRY",
                        color = theme.textTertiary,
                        fontFamily = theme.fontCategoryHeader,
                        fontSize = theme.scaledSp(11f),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "JVM Heap: ${MetaToolsSharedUtils.formatBytes(snapshot.usedHeapBytes)} / ${MetaToolsSharedUtils.formatBytes(snapshot.maxHeapBytes)}",
                            color = theme.textPrimary,
                            fontSize = theme.scaledSp(13f),
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = theme.fontFlagCode
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f%%", snapshot.usedHeapPercent),
                            color = if (snapshot.usedHeapPercent > 80f) theme.errorColor else theme.accent,
                            fontSize = theme.scaledSp(12.5f),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (snapshot.usedHeapPercent / 100f).coerceIn(0f, 1f) },
                        color = if (snapshot.usedHeapPercent > 80f) theme.errorColor else theme.progressActive,
                        trackColor = theme.progressTrack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DiagStatTile(
                            label = "Peak Heap",
                            value = MetaToolsSharedUtils.formatBytes(snapshot.peakMemoryBytes),
                            color = theme.infoColor,
                            modifier = Modifier.weight(1f)
                        )
                        DiagStatTile(
                            label = "Native Heap",
                            value = MetaToolsSharedUtils.formatBytes(snapshot.nativeHeapBytes),
                            color = theme.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        DiagStatTile(
                            label = "Free Headroom",
                            value = MetaToolsSharedUtils.formatBytes(snapshot.freeHeapBytes),
                            color = theme.accent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 120Hz Display & Refresh Rate Control Card
        item(key = "diag_display_refresh") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
                colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
                shape = RoundedCornerShape(theme.cardRadius)
            ) {
                Column(
                    modifier = Modifier.padding(theme.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "DISPLAY & 120HZ ADAPTIVE REFRESH",
                            color = theme.textTertiary,
                            fontFamily = theme.fontCategoryHeader,
                            fontSize = theme.scaledSp(11f),
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                        StatusPill(
                            text = "${displayStatus.activeRefreshHz.toInt()} Hz",
                            color = if (displayStatus.isHighRefreshActive) theme.successColor else theme.accent
                        )
                    }
                    Text(
                        text = "Supported Rates: ${displayStatus.supportedRatesHz.joinToString(", ") { "${it.toInt()}Hz" }} • Max Hardware: ${displayStatus.maxSupportedHz.toInt()}Hz",
                        color = theme.textSecondary,
                        fontSize = theme.scaledSp(11.5f)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RefreshRatePreference.entries.forEach { pref ->
                            QuickStudioChip(
                                label = when (pref) {
                                    RefreshRatePreference.AUTO_HIGHEST -> "Auto Highest"
                                    RefreshRatePreference.MATCH_120HZ -> "120Hz"
                                    RefreshRatePreference.MATCH_90HZ -> "90Hz"
                                    RefreshRatePreference.SYSTEM_DEFAULT -> "60Hz / System"
                                },
                                color = if (displayStatus.preference == pref) theme.accent else theme.textSecondary,
                                onClick = {
                                    DisplayRefreshController.setPreference(context as? Activity, context, pref)
                                },
                                testTag = "diag_refresh_${pref.name}"
                            )
                        }
                    }
                }
            }
        }

        // Storage & Cache File Manager Card
        item(key = "diag_storage_manager") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
                colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
                shape = RoundedCornerShape(theme.cardRadius)
            ) {
                Column(
                    modifier = Modifier.padding(theme.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "STORAGE & CACHE FILE MANAGER",
                            color = theme.textTertiary,
                            fontFamily = theme.fontCategoryHeader,
                            fontSize = theme.scaledSp(11f),
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                        StatusPill(
                            text = MetaToolsSharedUtils.formatBytes(storageReport?.totalManagedBytes ?: 0L),
                            color = theme.infoColor
                        )
                    }
                    storageReport?.items?.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(theme.background)
                                .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.label,
                                    color = theme.textPrimary,
                                    fontSize = theme.scaledSp(12f),
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${item.relativePath} • ${item.fileCount} file(s) • ${MetaToolsSharedUtils.formatBytes(item.bytes)}",
                                    color = theme.textSecondary,
                                    fontFamily = theme.fontFlagCode,
                                    fontSize = theme.scaledSp(10.5f)
                                )
                            }
                            if (item.canSafelyClear && item.bytes > 0L) {
                                QuickStudioChip(
                                    label = "Clean",
                                    color = theme.warningColor,
                                    onClick = {
                                        coroutineScope.launch {
                                            withContext(Dispatchers.IO) {
                                                PerformanceDiagnosticsManager.clearStorageBucket(context, item.id)
                                            }
                                            storageReport = withContext(Dispatchers.IO) {
                                                PerformanceDiagnosticsManager.computeStorageInventory(context)
                                            }
                                        }
                                    },
                                    testTag = "diag_clean_${item.id}"
                                )
                            }
                        }
                    }
                }
            }
        }

        // Module I: Global File Manager (Search, Duplicates, Checksums, 2-File Compare, Batch Share/Delete)
        item(key = "diag_global_file_manager") {
            GlobalFileManagerSection(
                onShareFileUri = { uri, mimeType, title -> viewModel.shareFile(uri, mimeType, title) },
                onShareBatchText = { text, title -> viewModel.shareText(text, title) },
                onToast = { message -> viewModel.showToast(message) }
            )
        }

        // Live QA Self-Check Verification Card
        item(key = "diag_qa_runner") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
                colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
                shape = RoundedCornerShape(theme.cardRadius)
            ) {
                Column(
                    modifier = Modifier.padding(theme.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "LIVE QA SELF-CHECK VERIFICATION",
                            color = theme.textTertiary,
                            fontFamily = theme.fontCategoryHeader,
                            fontSize = theme.scaledSp(11f),
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                        qaReport?.let { rep ->
                            StatusPill(
                                text = "${rep.passedCount}/${rep.totalCount} PASS (${rep.totalDurationMs}ms)",
                                color = if (rep.passedCount == rep.totalCount) theme.successColor else theme.errorColor
                            )
                        }
                    }
                    Button(
                        onClick = {
                            if (!isRunningQa) {
                                isRunningQa = true
                                coroutineScope.launch {
                                    val result = withContext(Dispatchers.Default) {
                                        PerformanceDiagnosticsManager.runSelfCheckVerification(context, allFlags)
                                    }
                                    qaReport = result
                                    isRunningQa = false
                                }
                            }
                        },
                        enabled = !isRunningQa,
                        colors = theme.primaryButtonColors(),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("button_diagnostics_run_qa")
                    ) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isRunningQa) "Running Verification..." else "Run Non-Destructive Self-Check",
                            fontFamily = theme.fontButton,
                            fontSize = theme.scaledSp(12f),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    qaReport?.items?.forEach { chk ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(theme.background)
                                .border(1.dp, if (chk.passed) theme.successColor.copy(alpha = 0.4f) else theme.errorColor, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(chk.name, color = theme.textPrimary, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.SemiBold)
                                Text("${chk.detail} (${chk.durationMs}ms)", color = theme.textSecondary, fontSize = theme.scaledSp(10.5f))
                            }
                            StatusPill(
                                text = if (chk.passed) "PASS" else "FAIL",
                                color = if (chk.passed) theme.successColor else theme.errorColor
                            )
                        }
                    }
                }
            }
        }

        // Index Cache & Last File Metrics Card
        item(key = "diag_cache_file") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius)),
                colors = CardDefaults.cardColors(containerColor = theme.cardContainerColor()),
                shape = RoundedCornerShape(theme.cardRadius)
            ) {
                Column(
                    modifier = Modifier.padding(theme.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "MAPPING INDEX & DATASET METRICS",
                        color = theme.textTertiary,
                        fontFamily = theme.fontCategoryHeader,
                        fontSize = theme.scaledSp(11f),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DiagStatTile(
                            label = "Last File",
                            value = MetaToolsSharedUtils.formatBytes(snapshot.lastLoadedFileSizeBytes),
                            color = theme.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        DiagStatTile(
                            label = "Universal",
                            value = snapshot.lastUniversalFlagCount.toString(),
                            color = theme.accent,
                            modifier = Modifier.weight(1f)
                        )
                        DiagStatTile(
                            label = "Sub-Flags",
                            value = snapshot.lastSubFlagCount.toString(),
                            color = theme.infoColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DiagStatTile(
                            label = "Cache Hits",
                            value = snapshot.cacheHitCount.toString(),
                            color = theme.accent,
                            modifier = Modifier.weight(1f)
                        )
                        DiagStatTile(
                            label = "Cache Misses",
                            value = snapshot.cacheMissCount.toString(),
                            color = theme.warningColor,
                            modifier = Modifier.weight(1f)
                        )
                        DiagStatTile(
                            label = "Completed",
                            value = snapshot.completedOperationsCount.toString(),
                            color = theme.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        DiagStatTile(
                            label = "Failed / Canc",
                            value = "${snapshot.failedOperationsCount}/${snapshot.cancelledOperationsCount}",
                            color = if (snapshot.failedOperationsCount > 0) theme.errorColor else theme.textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (snapshot.activeMappingSourceName.isNotBlank()) {
                        Text(
                            text = "Source: ${snapshot.activeMappingSourceName} (${snapshot.activeMappingFingerprint.take(12)})",
                            color = theme.textSecondary,
                            fontSize = theme.scaledSp(11f),
                            fontFamily = theme.fontFlagCode
                        )
                    }
                }
            }
        }

        // Last Error Card
        if (snapshot.lastError != null) {
            val err = snapshot.lastError!!
            item(key = "diag_last_error") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, theme.errorColor.copy(alpha = 0.55f), RoundedCornerShape(theme.cardRadius)),
                    colors = CardDefaults.cardColors(containerColor = theme.errorContainer),
                    shape = RoundedCornerShape(theme.cardRadius)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "LAST RECORDED ERROR • ${err.toolId} (${err.stage.label})",
                            color = theme.errorColor,
                            fontSize = theme.scaledSp(11f),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${err.errorType}: ${err.message}",
                            color = theme.errorContent,
                            fontSize = theme.scaledSp(12f)
                        )
                    }
                }
            }
        }

        // Active Background Jobs
        item(key = "diag_active_jobs_hdr") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ACTIVE BACKGROUND JOBS (${snapshot.activeJobs.size})",
                    color = theme.textTertiary,
                    fontFamily = theme.fontCategoryHeader,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
                if (snapshot.activeJobs.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { PerformanceDiagnosticsManager.cancelAllJobs() },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.errorColor),
                        shape = RoundedCornerShape(theme.buttonRadius),
                        modifier = Modifier.testTag("button_diagnostics_cancel_all")
                    ) {
                        Text("Cancel All", fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (snapshot.activeJobs.isEmpty()) {
            item(key = "diag_no_jobs") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(theme.cardRadius))
                        .background(theme.cardContainerColor())
                        .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                        .padding(14.dp)
                ) {
                    Text(
                        text = "No active background jobs running.",
                        color = theme.textSecondary,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(12f)
                    )
                }
            }
        } else {
            items(
                items = snapshot.activeJobs,
                key = { "job_${it.jobId}" }
            ) { job ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(theme.cardRadius))
                        .background(theme.cardContainerColor())
                        .border(1.dp, theme.accentBorder, RoundedCornerShape(theme.cardRadius))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${job.title} • ${job.stage.label}",
                            color = theme.textPrimary,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(12.5f),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${job.toolId} • ${job.processedCount}/${job.totalCount}",
                            color = theme.accent,
                            fontSize = theme.scaledSp(11f),
                            fontFamily = theme.fontFlagCode
                        )
                    }
                    IconButton(
                        onClick = { PerformanceDiagnosticsManager.cancelJob(job.jobId) },
                        modifier = Modifier.testTag("cancel_job_${job.jobId}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cancel,
                            contentDescription = "Cancel job",
                            tint = theme.errorColor
                        )
                    }
                }
            }
        }

        // Stage Timings Header
        item(key = "diag_timings_hdr") {
            Text(
                text = "RECENT STAGE TIMINGS (${snapshot.recentTimings.size})",
                color = theme.textTertiary,
                fontFamily = theme.fontCategoryHeader,
                fontSize = theme.scaledSp(11f),
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (snapshot.recentTimings.isEmpty()) {
            item(key = "diag_no_timings") {
                Text(
                    text = "No stage timings recorded yet. Import, analyze, or compare files to capture telemetry.",
                    color = theme.textSecondary,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(12f)
                )
            }
        } else {
            items(
                items = snapshot.recentTimings,
                key = { "timing_${it.id}" }
            ) { rec ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.cardContainerColor())
                        .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${rec.toolId} • ${rec.stage.label}",
                            color = if (rec.success) theme.textPrimary else theme.errorColor,
                            fontFamily = theme.fontBody,
                            fontSize = theme.scaledSp(12f),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val metaParts = buildList {
                            if (rec.itemCount > 0) add("${rec.itemCount} items")
                            if (rec.byteSize > 0L) add(MetaToolsSharedUtils.formatBytes(rec.byteSize))
                            add(formatClock(rec.timestamp))
                        }
                        Text(
                            text = metaParts.joinToString(" • "),
                            color = theme.textTertiary,
                            fontFamily = theme.fontBody,
                            fontSize = theme.scaledSp(10.5f)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (rec.success) theme.accentContainer else theme.errorContainer)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${rec.durationMs} ms",
                            color = if (rec.success) theme.accent else theme.errorColor,
                            fontSize = theme.scaledSp(11.5f),
                            fontFamily = theme.fontFlagCode,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagStatTile(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(theme.background)
            .border(1.dp, theme.border, RoundedCornerShape(8.dp))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            color = color,
            fontSize = theme.scaledSp(12f),
            fontWeight = FontWeight.Bold,
            fontFamily = theme.fontFlagCode,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        HorizontalDivider(
            color = theme.divider,
            modifier = Modifier.padding(vertical = 3.dp)
        )
        Text(
            text = label,
            color = theme.textTertiary,
            fontFamily = theme.fontBody,
            fontSize = theme.scaledSp(10f),
            maxLines = 1
        )
    }
}

private fun formatClock(ts: Long): String {
    return SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(ts))
}
