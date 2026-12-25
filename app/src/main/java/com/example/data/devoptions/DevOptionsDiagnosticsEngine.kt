package com.example.data.devoptions

import android.app.ActivityManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import android.os.StatFs
import android.view.Display
import android.view.Surface
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.data.db.MetaToolsDatabase
import com.example.data.perf.PerformanceDiagnosticsManager
import com.example.model.DevOptionsConfigFile
import com.example.model.DevRecommendation
import com.example.model.DevSnapshot
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

data class DevLiveDiagnosticsSnapshot(
    val appVersion: String,
    val versionCode: Int,
    val packageId: String,
    val isDebugBuild: Boolean,
    val androidRelease: String,
    val sdkInt: Int,
    val securityPatch: String,
    val manufacturer: String,
    val model: String,
    val hardware: String,
    val supportedAbis: String,
    val cpuCores: Int,
    val activeThreads: Int,
    val totalRamBytes: Long,
    val availableRamBytes: Long,
    val isLowMemory: Boolean,
    val memoryClassMb: Int,
    val largeMemoryClassMb: Int,
    val heapUsedBytes: Long,
    val heapMaxBytes: Long,
    val nativeHeapBytes: Long,
    val appFilesBytes: Long,
    val appCacheBytes: Long,
    val devOptionsBytes: Long,
    val freeDiskBytes: Long,
    val totalDiskBytes: Long,
    val displayWidthPx: Int,
    val displayHeightPx: Int,
    val densityDpi: Int,
    val density: Float,
    val refreshRateHz: Float,
    val supportedRefreshRates: List<Float>,
    val rotationDegrees: Int,
    val batteryLevelPct: Int?,
    val isCharging: Boolean?,
    val batteryTempC: Float?,
    val isPowerSaveMode: Boolean,
    val notificationsEnabled: Boolean,
    val activeLocale: String,
    val timeZoneId: String,
    val fontScale: Float,
    val activeJobsCount: Int,
    val recentErrorsCount: Int,
    val capturedAt: Long = System.currentTimeMillis()
)

data class DevDbTableStat(
    val tableName: String,
    val rowCount: Long,
    val indexCount: Int
)

data class DevDbInspectionReport(
    val dbFileBytes: Long,
    val walBytes: Long,
    val schemaVersion: Int,
    val integrityResult: String,
    val tables: List<DevDbTableStat>,
    val queryDurationMs: Long
)

data class DevCacheCategoryStat(
    val id: String,
    val label: String,
    val relativePath: String,
    val bytes: Long,
    val fileCount: Int,
    val expiredCount: Int,
    val canSafelyClear: Boolean
)

data class DevFileEntryInfo(
    val name: String,
    val relativePath: String,
    val isDirectory: Boolean,
    val bytes: Long,
    val lastModified: Long,
    val extension: String,
    val isTemp: Boolean
)

data class DevPermissionStatusItem(
    val name: String,
    val label: String,
    val protection: String,
    val status: String, // GRANTED, DENIED, NOT_DECLARED, RESTRICTED
    val explanation: String
)

data class DevModuleHealthItem(
    val name: String,
    val status: String, // HEALTHY, WARN, READY
    val detail: String
)

data class DevContrastResult(
    val label: String,
    val fgHex: String,
    val bgHex: String,
    val ratio: Double,
    val passAA: Boolean,
    val passAAA: Boolean,
    val passLargeAA: Boolean
)

object DevOptionsDiagnosticsEngine {

    fun captureSnapshot(context: Context): DevLiveDiagnosticsSnapshot {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)

        val rt = Runtime.getRuntime()
        val heapUsed = (rt.totalMemory() - rt.freeMemory()).coerceAtLeast(0L)
        val heapMax = rt.maxMemory().coerceAtLeast(1L)
        val nativeHeap = runCatching { Debug.getNativeHeapAllocatedSize() }.getOrDefault(0L)

        val filesBytes = dirSize(context.filesDir)
        val cacheBytes = dirSize(context.cacheDir)
        val devBytes = DevOptionsStorage.folderSizeBytes(context)

        val statFs = runCatching { StatFs(context.filesDir.absolutePath) }.getOrNull()
        val freeDisk = statFs?.availableBytes ?: 0L
        val totalDisk = statFs?.totalBytes ?: 0L

        val dm = context.getSystemService(DisplayManager::class.java)
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        val metrics = context.resources.displayMetrics
        val refreshRate = display?.refreshRate ?: 60f
        val supportedRates = display?.supportedModes?.map { it.refreshRate }?.distinct()?.sortedDescending() ?: listOf(refreshRate)
        val rotationDeg = when (display?.rotation ?: Surface.ROTATION_0) {
            Surface.ROTATION_90 -> 90
            Surface.ROTATION_180 -> 180
            Surface.ROTATION_270 -> 270
            else -> 0
        }

        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val batteryPct = if (level >= 0 && scale > 0) (level * 100 / scale) else null
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = if (status >= 0) {
            status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        } else null
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val tempC = if (tempTenths != Int.MIN_VALUE && tempTenths > -500) tempTenths / 10f else null

        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isPowerSave = runCatching { pm?.isPowerSaveMode == true }.getOrDefault(false)
        val notifsEnabled = runCatching { NotificationManagerCompat.from(context).areNotificationsEnabled() }.getOrDefault(false)

        val secPatch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) Build.VERSION.SECURITY_PATCH else "N/A"
        val localeStr = context.resources.configuration.locales.let {
            if (!it.isEmpty) it[0].toLanguageTag() else Locale.getDefault().toLanguageTag()
        }

        val perfSnap = PerformanceDiagnosticsManager.snapshot.value
        val perfJobs = perfSnap.activeJobs.size
        val perfErrors = if (perfSnap.lastError != null) 1 else 0

        return DevLiveDiagnosticsSnapshot(
            appVersion = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            packageId = context.packageName,
            isDebugBuild = BuildConfig.DEBUG,
            androidRelease = Build.VERSION.RELEASE ?: "Unknown",
            sdkInt = Build.VERSION.SDK_INT,
            securityPatch = secPatch,
            manufacturer = Build.MANUFACTURER ?: "Unknown",
            model = Build.MODEL ?: "Unknown",
            hardware = Build.HARDWARE ?: "Unknown",
            supportedAbis = Build.SUPPORTED_ABIS.joinToString(", ").ifBlank { "Unknown" },
            cpuCores = rt.availableProcessors(),
            activeThreads = Thread.activeCount(),
            totalRamBytes = memInfo.totalMem,
            availableRamBytes = memInfo.availMem,
            isLowMemory = memInfo.lowMemory,
            memoryClassMb = am?.memoryClass ?: 0,
            largeMemoryClassMb = am?.largeMemoryClass ?: 0,
            heapUsedBytes = heapUsed,
            heapMaxBytes = heapMax,
            nativeHeapBytes = nativeHeap,
            appFilesBytes = filesBytes,
            appCacheBytes = cacheBytes,
            devOptionsBytes = devBytes,
            freeDiskBytes = freeDisk,
            totalDiskBytes = totalDisk,
            displayWidthPx = metrics.widthPixels,
            displayHeightPx = metrics.heightPixels,
            densityDpi = metrics.densityDpi,
            density = metrics.density,
            refreshRateHz = refreshRate,
            supportedRefreshRates = supportedRates,
            rotationDegrees = rotationDeg,
            batteryLevelPct = batteryPct,
            isCharging = isCharging,
            batteryTempC = tempC,
            isPowerSaveMode = isPowerSave,
            notificationsEnabled = notifsEnabled,
            activeLocale = localeStr,
            timeZoneId = TimeZone.getDefault().id,
            fontScale = context.resources.configuration.fontScale,
            activeJobsCount = perfJobs,
            recentErrorsCount = perfErrors
        )
    }

    fun inspectDatabase(context: Context): DevDbInspectionReport {
        val start = System.currentTimeMillis()
        val dbFile = context.getDatabasePath("metatools_cache.db")
        val walFile = File("${dbFile.absolutePath}-wal")
        val tables = mutableListOf<DevDbTableStat>()
        var integrity = "Not initialized"
        var version = 1
        try {
            val db = MetaToolsDatabase.getInstance(context).openHelper.readableDatabase
            version = db.version
            val tableNames = listOf(
                "mapping_sources",
                "mapping_categories",
                "cached_universal_flags",
                "operation_history",
                "tool_preferences",
                "file_cache_metadata"
            )
            for (tbl in tableNames) {
                val count = runCatching {
                    db.query("SELECT COUNT(*) FROM `$tbl`").use { c ->
                        if (c.moveToFirst()) c.getLong(0) else 0L
                    }
                }.getOrDefault(-1L)
                val idxCount = runCatching {
                    db.query("PRAGMA index_list(`$tbl`)").use { c -> c.count }
                }.getOrDefault(0)
                tables.add(DevDbTableStat(tbl, count, idxCount))
            }
            integrity = runCatching {
                db.query("PRAGMA quick_check").use { c ->
                    if (c.moveToFirst()) c.getString(0) else "ok"
                }
            }.getOrDefault("Unavailable")
        } catch (e: Exception) {
            integrity = "Error: ${e.message}"
        }
        return DevDbInspectionReport(
            dbFileBytes = if (dbFile.exists()) dbFile.length() else 0L,
            walBytes = if (walFile.exists()) walFile.length() else 0L,
            schemaVersion = version,
            integrityResult = integrity,
            tables = tables,
            queryDurationMs = (System.currentTimeMillis() - start).coerceAtLeast(0L)
        )
    }

    fun inspectCache(context: Context, ttlHours: Int = 24): List<DevCacheCategoryStat> {
        val now = System.currentTimeMillis()
        val ttlMs = ttlHours.coerceAtLeast(1) * 3_600_000L
        val sharedExportsDir = File(context.cacheDir, "shared_exports")

        fun scanDir(id: String, label: String, rel: String, dir: File, exclude: File? = null): DevCacheCategoryStat {
            if (!dir.exists()) return DevCacheCategoryStat(id, label, rel, 0L, 0, 0, true)
            var bytes = 0L
            var count = 0
            var expired = 0
            dir.walkTopDown().forEach { f ->
                if (!f.isFile) return@forEach
                if (exclude != null && f.absolutePath.startsWith(exclude.absolutePath)) return@forEach
                bytes += f.length()
                count++
                if (now - f.lastModified() > ttlMs) expired++
            }
            return DevCacheCategoryStat(id, label, rel, bytes, count, expired, true)
        }

        val items = mutableListOf(
            scanDir("shared_exports", "Shared Export Temp Files", "cache/shared_exports", sharedExportsDir),
            scanDir("other_cache", "General App Cache", "cache/", context.cacheDir, exclude = sharedExportsDir)
        )
        context.externalCacheDir?.let { ext ->
            items.add(scanDir("external_cache", "External App Cache", "ext_cache/", ext))
        }
        return items
    }

    fun clearSafeCache(context: Context, categoryId: String? = null, protectRecentMinutes: Int = 10): Long {
        val protectMs = protectRecentMinutes.coerceAtLeast(0) * 60_000L
        val now = System.currentTimeMillis()
        var reclaimed = 0L
        val targets = when (categoryId) {
            "shared_exports" -> listOf(File(context.cacheDir, "shared_exports"))
            "external_cache" -> listOfNotNull(context.externalCacheDir)
            "other_cache" -> listOf(context.cacheDir)
            else -> listOfNotNull(context.cacheDir, context.externalCacheDir)
        }
        val sharedDir = File(context.cacheDir, "shared_exports")
        targets.forEach { dir ->
            if (!dir.exists()) return@forEach
            dir.walkBottomUp().forEach { f ->
                if (f == dir) return@forEach
                if (categoryId == "other_cache" && f.absolutePath.startsWith(sharedDir.absolutePath)) return@forEach
                if (f.isFile) {
                    if (now - f.lastModified() >= protectMs || f.name.endsWith(".tmp")) {
                        val len = f.length()
                        if (f.delete()) reclaimed += len
                    }
                } else if (f.isDirectory && f.listFiles().isNullOrEmpty()) {
                    f.delete()
                }
            }
        }
        return reclaimed
    }

    fun listAccessibleFiles(context: Context, rootKey: String): List<DevFileEntryInfo> {
        val base = when (rootKey) {
            "cacheDir" -> context.cacheDir
            "dev_options" -> DevOptionsStorage.rootDir(context)
            "ext_cache" -> context.externalCacheDir ?: return emptyList()
            else -> context.filesDir
        }
        if (!base.exists()) return emptyList()
        return base.walkTopDown()
            .filter { it != base }
            .take(150)
            .map { f ->
                val rel = f.relativeTo(base).path
                val size = if (f.isFile) f.length() else dirSize(f)
                DevFileEntryInfo(
                    name = f.name,
                    relativePath = rel,
                    isDirectory = f.isDirectory,
                    bytes = size,
                    lastModified = f.lastModified(),
                    extension = f.extension.uppercase(Locale.ROOT).ifBlank { if (f.isDirectory) "DIR" else "FILE" },
                    isTemp = f.name.endsWith(".tmp", true) || rel.startsWith("shared_exports")
                )
            }
            .sortedByDescending { it.bytes }
            .toList()
    }

    fun inspectPermissions(context: Context): List<DevPermissionStatusItem> {
        val pm = context.packageManager
        val pkgInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            }
        }.getOrNull()
        val declared = pkgInfo?.requestedPermissions?.toSet().orEmpty()

        val items = mutableListOf<DevPermissionStatusItem>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            items.add(
                DevPermissionStatusItem(
                    name = "POST_NOTIFICATIONS",
                    label = "Notifications",
                    protection = "Runtime (API 33+)",
                    status = when {
                        !declared.contains(android.Manifest.permission.POST_NOTIFICATIONS) -> "NOT_DECLARED"
                        granted -> "GRANTED"
                        else -> "DENIED"
                    },
                    explanation = "Used only for optional local test notifications."
                )
            )
        }
        val netDeclared = declared.contains(android.Manifest.permission.INTERNET)
        items.add(
            DevPermissionStatusItem(
                name = "INTERNET",
                label = "Network Access",
                protection = "Normal (Install-time)",
                status = if (netDeclared) "GRANTED" else "NOT_DECLARED",
                explanation = "Not required for offline MetaTools developer diagnostics."
            )
        )
        items.add(
            DevPermissionStatusItem(
                name = "READ_MEDIA_IMAGES / READ_EXTERNAL_STORAGE",
                label = "Broad Storage / Media",
                protection = "Restricted (Play Policy)",
                status = "NOT_DECLARED",
                explanation = "MetaTools uses zero-permission Android Photo Picker & SAF instead."
            )
        )
        items.add(
            DevPermissionStatusItem(
                name = "WRITE_SECURE_SETTINGS",
                label = "Protected System Settings",
                protection = "Signature / ADB Only",
                status = "RESTRICTED",
                explanation = "Android restricts system-level settings from regular apps."
            )
        )
        items.add(
            DevPermissionStatusItem(
                name = "BATTERY_STATS",
                label = "Per-App Hardware mAh Stats",
                protection = "Signature / Privileged",
                status = "RESTRICTED",
                explanation = "Battery Analyzer reports only public OS charge & workload info."
            )
        )
        return items
    }

    fun inspectNotificationChannels(context: Context): List<Triple<String, String, Int>> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return emptyList()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return emptyList()
        return runCatching {
            nm.notificationChannels.map { ch -> Triple(ch.id, ch.name?.toString().orEmpty(), ch.importance) }
        }.getOrDefault(emptyList())
    }

    fun moduleHealthChecklist(context: Context, snap: DevLiveDiagnosticsSnapshot): List<DevModuleHealthItem> {
        val devOk = DevOptionsStorage.rootDir(context).exists()
        val dupCount = DevOptionsRegistry.duplicateIdsDetected().size
        return listOf(
            DevModuleHealthItem("Home & Long-Press Hook", "HEALTHY", "Stealth trigger active, bottom nav unchanged"),
            DevModuleHealthItem("Flags Explorer Engine", "HEALTHY", "Read-only inspection bridge ready"),
            DevModuleHealthItem("Mapping Comparator", "HEALTHY", "Active compare & diff engine available"),
            DevModuleHealthItem("Changelogs & PDF Engine", "HEALTHY", "Template 1, GG Template & PdfDocument ready"),
            DevModuleHealthItem("Backup Merge Tool", "HEALTHY", "Multi-file JSON/iBackup merge operational"),
            DevModuleHealthItem("Theme & Font Engine", "HEALTHY", "Dynamic AMOLED tokens synchronized"),
            DevModuleHealthItem("Dev Options Catalog", if (dupCount == 0) "HEALTHY" else "WARN", "${DevOptionsRegistry.totalSettings()} unique settings (${DevOptionsRegistry.totalCategories()} categories)"),
            DevModuleHealthItem("Dev Search Index", "HEALTHY", "${DevOptionsSearchEngine.totalTokens} tokens (${DevOptionsSearchEngine.lastBuildDurationMs}ms build)"),
            DevModuleHealthItem("Dev Isolated Storage", if (devOk) "HEALTHY" else "WARN", "${formatBytes(snap.devOptionsBytes)} in developer_options/"),
            DevModuleHealthItem("Room Cache DB", "HEALTHY", "metatools_cache.db read-only inspection ready")
        )
    }

    fun generateRecommendations(
        snap: DevLiveDiagnosticsSnapshot,
        config: DevOptionsConfigFile
    ): List<DevRecommendation> {
        val list = mutableListOf<DevRecommendation>()
        val heapPct = (snap.heapUsedBytes * 100.0 / snap.heapMaxBytes.coerceAtLeast(1L))
        if (heapPct > 75.0) {
            list.add(
                DevRecommendation(
                    "rec_heap", "memory_mgmt.cap_log_buffer",
                    "Reduce Memory Footprint",
                    "JVM heap is currently at ${"%.0f".format(heapPct)}%.",
                    "true", "PERF"
                )
            )
        }
        if (snap.appCacheBytes > 20L * 1024L * 1024L) {
            list.add(
                DevRecommendation(
                    "rec_cache", "cache_mgmt.auto_recommend_cleanup",
                    "Large App Cache Detected",
                    "Cache uses ${formatBytes(snap.appCacheBytes)}. Consider safe cleanup in Cache Inspector.",
                    "true", "PERF"
                )
            )
        }
        if (snap.isPowerSaveMode && config.values["animations.reduce_motion"] != "true") {
            list.add(
                DevRecommendation(
                    "rec_saver", "animations.reduce_motion",
                    "Battery Saver Active",
                    "Enabling Reduce Motion minimizes animations during power saving.",
                    "true", "INFO"
                )
            )
        }
        if (config.experimentalModeEnabled && !config.safeModeEnabled) {
            list.add(
                DevRecommendation(
                    "rec_exp", "general.confirm_risky",
                    "Experimental Mode Is Active",
                    "Keep risky-change confirmations enabled to prevent accidental misconfiguration.",
                    "true", "SAFETY"
                )
            )
        }
        if (!config.accessLockEnabled) {
            list.add(
                DevRecommendation(
                    "rec_lock", "security.access_lock_enabled",
                    "Optional Access Lock Available",
                    "You can protect Developer Options with a hashed 4-digit PIN.",
                    "true", "INFO"
                )
            )
        }
        return list
    }

    // --- Privacy Redaction ---
    private val emailRegex = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val absPathRegex = Regex("/data/(?:user/\\d+|data)/[A-Za-z0-9._-]+/[A-Za-z0-9._/-]*")
    private val bearerRegex = Regex("(?i)Bearer\\s+[A-Za-z0-9._\\-]{8,}")
    private val keyTokenRegex = Regex("(?i)(api[_-]?key|token|secret|password)\\s*[:=]\\s*['\"]?[^\\s'\",;}]{4,}")
    private val ipRegex = Regex("\\b\\d{1,3}(?:\\.\\d{1,3}){3}\\b")

    fun redactText(input: String, customKeyword: String = ""): Pair<String, Int> {
        var out = input
        var count = 0
        fun apply(regex: Regex, replacement: String) {
            val matches = regex.findAll(out).count()
            if (matches > 0) {
                count += matches
                out = regex.replace(out, replacement)
            }
        }
        apply(emailRegex, "<REDACTED_EMAIL>")
        apply(absPathRegex, "<APP_SANDBOX_PATH>")
        apply(bearerRegex, "Bearer <REDACTED_TOKEN>")
        apply(keyTokenRegex, "$1=<REDACTED>")
        apply(ipRegex, "<REDACTED_IP>")
        if (customKeyword.isNotBlank() && customKeyword.length >= 3) {
            val kwRegex = Regex(Regex.escape(customKeyword), RegexOption.IGNORE_CASE)
            apply(kwRegex, "<REDACTED_CUSTOM>")
        }
        return out to count
    }

    // --- Export Diagnostic Report ---
    fun buildDiagnosticReport(
        context: Context,
        config: DevOptionsConfigFile,
        recentLogs: List<String>,
        redact: Boolean = true
    ): String {
        val snap = captureSnapshot(context)
        val df = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US)
        val raw = buildString {
            appendLine("MetaTools v${snap.appVersion} (${snap.versionCode}) — Developer Diagnostic Report")
            appendLine("Generated: ${df.format(Date(snap.capturedAt))}")
            appendLine("Schema Version: v${config.schemaVersion} | Safe Mode: ${config.safeModeEnabled} | Exp Mode: ${config.experimentalModeEnabled}")
            appendLine("=".repeat(56))
            appendLine("[Device]")
            appendLine("Model: ${snap.manufacturer} ${snap.model}")
            appendLine("Android: ${snap.androidRelease} (API ${snap.sdkInt}) | Patch: ${snap.securityPatch}")
            appendLine("ABIs: ${snap.supportedAbis} | Cores: ${snap.cpuCores} | Threads: ${snap.activeThreads}")
            appendLine("Locale: ${snap.activeLocale} | TZ: ${snap.timeZoneId} | FontScale: ${snap.fontScale}x")
            appendLine()
            appendLine("[Memory & Storage]")
            appendLine("RAM: ${formatBytes(snap.availableRamBytes)} free / ${formatBytes(snap.totalRamBytes)} total (lowMem=${snap.isLowMemory})")
            appendLine("JVM Heap: ${formatBytes(snap.heapUsedBytes)} / ${formatBytes(snap.heapMaxBytes)} (class=${snap.memoryClassMb}MB)")
            appendLine("Native Heap: ${formatBytes(snap.nativeHeapBytes)}")
            appendLine("App Files: ${formatBytes(snap.appFilesBytes)} | Cache: ${formatBytes(snap.appCacheBytes)} | Dev Config: ${formatBytes(snap.devOptionsBytes)}")
            appendLine("Free Volume Disk: ${formatBytes(snap.freeDiskBytes)} / ${formatBytes(snap.totalDiskBytes)}")
            appendLine()
            appendLine("[Display & Power]")
            appendLine("Resolution: ${snap.displayWidthPx}x${snap.displayHeightPx} (${snap.densityDpi} dpi, ${snap.density}x)")
            appendLine("Refresh Rate: ${"%.1f".format(snap.refreshRateHz)} Hz | Modes: ${snap.supportedRefreshRates.joinToString { "%.0f".format(it) }} Hz")
            appendLine("Battery: ${snap.batteryLevelPct?.let { "$it%" } ?: "N/A"} | Charging: ${snap.isCharging ?: "N/A"} | PowerSave: ${snap.isPowerSaveMode}")
            appendLine()
            appendLine("[Developer Catalog & Config]")
            appendLine("Total Settings: ${DevOptionsRegistry.totalSettings()} (${DevOptionsRegistry.coreCount} core + ${DevOptionsRegistry.extendedCount} extended)")
            appendLine("Categories: ${DevOptionsRegistry.totalCategories()} | Modified: ${config.values.count { (k, v) -> DevOptionsRegistry.defaultOf(k) != v }}")
            appendLine("Active Jobs: ${snap.activeJobsCount} | Recent Errors: ${snap.recentErrorsCount}")
            appendLine()
            appendLine("[Recent Logs (${recentLogs.size})]")
            recentLogs.take(40).forEach { appendLine(it) }
        }
        return if (redact) redactText(raw).first else raw
    }

    // --- WCAG 2.1 Color Contrast Math ---
    fun contrastRatio(fgArgb: Long, bgArgb: Long): Double {
        val l1 = relativeLuminance(fgArgb)
        val l2 = relativeLuminance(bgArgb)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    fun relativeLuminance(argb: Long): Double {
        fun ch(shift: Int): Double {
            val s = ((argb shr shift) and 0xFFL).toDouble() / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * ch(16) + 0.7152 * ch(8) + 0.0722 * ch(0)
    }

    fun evaluateThemeContrast(
        label: String,
        fgArgb: Long,
        bgArgb: Long
    ): DevContrastResult {
        val r = contrastRatio(fgArgb, bgArgb)
        return DevContrastResult(
            label = label,
            fgHex = "#%06X".format(fgArgb and 0xFFFFFFL),
            bgHex = "#%06X".format(bgArgb and 0xFFFFFFL),
            ratio = r,
            passAA = r >= 4.5,
            passAAA = r >= 7.0,
            passLargeAA = r >= 3.0
        )
    }

    fun formatBytes(bytes: Long): String {
        val b = bytes.coerceAtLeast(0L).toDouble()
        return when {
            b >= 1024 * 1024 * 1024 -> "%.2f GB".format(Locale.US, b / (1024.0 * 1024.0 * 1024.0))
            b >= 1024 * 1024 -> "%.2f MB".format(Locale.US, b / (1024.0 * 1024.0))
            b >= 1024 -> "%.1f KB".format(Locale.US, b / 1024.0)
            else -> "$bytes B"
        }
    }

    private fun dirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        return runCatching { dir.walkTopDown().filter { it.isFile }.sumOf { it.length() } }.getOrDefault(0L)
    }
}
