package com.example.data.tools

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.util.DisplayMetrics
import android.view.Display
import com.example.R
import com.example.data.direct.DirectMediaManager
import com.example.data.direct.db.DirectLocalDatabase
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipFile
import kotlin.math.pow
import kotlin.math.sqrt

data class ApkInspectionReport(
    val fileName: String,
    val fileSizeBytes: Long,
    val packageName: String,
    val appLabel: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: String,
    val targetSdk: String,
    val abis: List<String>,
    val permissions: List<String>,
    val certSha256: String,
    val notes: String = ""
)

data class VisibleAppPermissions(
    val packageName: String,
    val appLabel: String,
    val versionName: String,
    val requestedPermissions: List<Pair<String, Boolean>> // name to granted
)

data class StorageBucketInfo(
    val label: String,
    val pathHint: String,
    val bytes: Long,
    val fileCount: Int,
    val clearable: Boolean = false
)

data class AppResourceEntry(
    val kind: String, // Drawable, String, Color
    val name: String,
    val detail: String,
    val resId: Int? = null
)

object AndroidSystemToolsEngine {

    // ---- APK Information Viewer (SAF zero-permission) ----
    @Suppress("DEPRECATION")
    fun inspectApkFromUri(context: Context, uri: Uri, displayName: String): Result<ApkInspectionReport> = runCatching {
        val tempFile = File(context.cacheDir, "apk_inspect_${System.currentTimeMillis()}.apk")
        try {
            val stream = context.contentResolver.openInputStream(uri) ?: error("Unable to open selected APK file.")
            stream.use { input -> tempFile.outputStream().use { out -> input.copyTo(out) } }
            val pm = context.packageManager
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_PERMISSIONS or PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                PackageManager.GET_PERMISSIONS or PackageManager.GET_SIGNATURES
            }
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(tempFile.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                pm.getPackageArchiveInfo(tempFile.absolutePath, flags)
            } ?: error("Selected file is not a valid Android APK archive.")

            val appInfo = pkgInfo.applicationInfo?.apply {
                sourceDir = tempFile.absolutePath
                publicSourceDir = tempFile.absolutePath
            }
            val label = runCatching { appInfo?.loadLabel(pm)?.toString() }.getOrNull().orEmpty().ifBlank { pkgInfo.packageName }
            val verCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pkgInfo.longVersionCode else pkgInfo.versionCode.toLong()
            val minSdk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) appInfo?.minSdkVersion?.toString() ?: "N/A" else "API < 24"
            val targetSdk = appInfo?.targetSdkVersion?.toString() ?: "N/A"
            val perms = pkgInfo.requestedPermissions?.toList().orEmpty().sorted()

            // Extract supported ABIs inside lib/ folder of the APK ZIP
            val abis = runCatching {
                ZipFile(tempFile).use { zip ->
                    zip.entries().asSequence()
                        .map { it.name }
                        .filter { it.startsWith("lib/") && it.count { c -> c == '/' } >= 2 }
                        .map { it.split("/")[1] }
                        .distinct()
                        .sorted()
                        .toList()
                }
            }.getOrDefault(emptyList())

            val certSha = extractCertSha256(pkgInfo)
            ApkInspectionReport(
                fileName = displayName,
                fileSizeBytes = tempFile.length(),
                packageName = pkgInfo.packageName,
                appLabel = label,
                versionName = pkgInfo.versionName ?: "N/A",
                versionCode = verCode,
                minSdk = minSdk,
                targetSdk = targetSdk,
                abis = if (abis.isEmpty()) listOf("Universal / No native .so libs") else abis,
                permissions = perms,
                certSha256 = certSha
            )
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    @Suppress("DEPRECATION")
    private fun extractCertSha256(info: PackageInfo): String {
        val rawCert = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
            } else {
                info.signatures?.firstOrNull()?.toByteArray()
            }
        }.getOrNull() ?: return "Unavailable"
        return runCatching {
            MessageDigest.getInstance("SHA-256").digest(rawCert).joinToString(":") { "%02X".format(it) }
        }.getOrDefault("Unavailable")
    }

    // ---- App Permission Viewer (respects Android 11+ package visibility) ----
    @Suppress("DEPRECATION")
    fun listVisiblePackagePermissions(context: Context): List<VisibleAppPermissions> {
        val pm = context.packageManager
        val packages = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
            } else {
                pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
            }
        }.getOrDefault(emptyList())

        return packages.map { pkg ->
            val label = runCatching { pkg.applicationInfo?.loadLabel(pm)?.toString() }.getOrNull().orEmpty().ifBlank { pkg.packageName }
            val names = pkg.requestedPermissions ?: emptyArray()
            val flags = pkg.requestedPermissionsFlags ?: IntArray(0)
            val perms = names.mapIndexed { idx, name ->
                val granted = idx < flags.size && (flags[idx] and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
                name to granted
            }.sortedByDescending { it.second }
            VisibleAppPermissions(
                packageName = pkg.packageName,
                appLabel = label,
                versionName = pkg.versionName ?: "N/A",
                requestedPermissions = perms
            )
        }.sortedWith(compareByDescending<VisibleAppPermissions> { it.packageName == context.packageName }.thenBy { it.appLabel.lowercase(Locale.ROOT) })
    }

    // ---- Device Information ----
    fun collectDeviceInfo(context: Context): Map<String, String> {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val rt = Runtime.getRuntime()
        return linkedMapOf(
            "Manufacturer" to Build.MANUFACTURER,
            "Brand" to Build.BRAND,
            "Model" to Build.MODEL,
            "Device / Product" to "${Build.DEVICE} / ${Build.PRODUCT}",
            "Android Version" to "Android ${Build.VERSION.RELEASE}",
            "API Level" to "${Build.VERSION.SDK_INT}",
            "Security Patch" to (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) Build.VERSION.SECURITY_PATCH else "N/A"),
            "Supported ABIs" to Build.SUPPORTED_ABIS.joinToString(", "),
            "CPU Cores" to "${rt.availableProcessors()}",
            "App Memory Class" to "${am?.memoryClass ?: 0} MB (Large: ${am?.largeMemoryClass ?: 0} MB)",
            "System RAM Total" to DirectMediaManager.formatBytes(memInfo.totalMem),
            "System RAM Available" to DirectMediaManager.formatBytes(memInfo.availMem),
            "JVM Heap Max" to DirectMediaManager.formatBytes(rt.maxMemory()),
            "Hardware" to Build.HARDWARE,
            "Board / Bootloader" to "${Build.BOARD} / ${Build.BOOTLOADER}"
        )
    }

    // ---- Screen Information ----
    @Suppress("DEPRECATION")
    fun collectScreenInfo(context: Context): Map<String, String> {
        val dm = context.getSystemService(DisplayManager::class.java)
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        val metrics: DisplayMetrics = context.resources.displayMetrics
        val densityBucket = when {
            metrics.densityDpi <= 120 -> "ldpi"
            metrics.densityDpi <= 160 -> "mdpi"
            metrics.densityDpi <= 240 -> "hdpi"
            metrics.densityDpi <= 320 -> "xhdpi"
            metrics.densityDpi <= 480 -> "xxhdpi"
            else -> "xxxhdpi"
        }
        val widthIn = metrics.widthPixels / metrics.xdpi.coerceAtLeast(1f)
        val heightIn = metrics.heightPixels / metrics.ydpi.coerceAtLeast(1f)
        val diagIn = sqrt(widthIn.toDouble().pow(2) + heightIn.toDouble().pow(2))
        val modes = display?.supportedModes?.map { String.format(Locale.US, "%dx%d @ %.1fHz", it.physicalWidth, it.physicalHeight, it.refreshRate) }
            ?.distinct()
            ?.joinToString(" • ") ?: "Unavailable"
        val curHz = display?.refreshRate?.let { String.format(Locale.US, "%.1f Hz", it) } ?: "N/A"
        val orientation = when (display?.rotation) {
            android.view.Surface.ROTATION_90 -> "Landscape (90°)"
            android.view.Surface.ROTATION_180 -> "Portrait Inverted (180°)"
            android.view.Surface.ROTATION_270 -> "Landscape Inverted (270°)"
            else -> "Portrait (0°)"
        }
        return linkedMapOf(
            "Resolution (px)" to "${metrics.widthPixels} × ${metrics.heightPixels}",
            "Viewport (dp)" to "${(metrics.widthPixels / metrics.density).toInt()} × ${(metrics.heightPixels / metrics.density).toInt()} dp",
            "Density Scale" to "${metrics.density}x ($densityBucket)",
            "Density DPI" to "${metrics.densityDpi} dpi (x=${metrics.xdpi.toInt()}, y=${metrics.ydpi.toInt()})",
            "Font Scale" to "${context.resources.configuration.fontScale}x",
            "Estimated Diagonal" to String.format(Locale.US, "%.2f in", diagIn),
            "Active Refresh Rate" to curHz,
            "Supported Modes" to modes,
            "Rotation" to orientation
        )
    }

    // ---- Resource Explorer (bundled MetaTools resources only) ----
    fun listBundledResources(context: Context): List<AppResourceEntry> = listOf(
        AppResourceEntry("Drawable", "ic_home", "Supplied MetaTools Home XML icon", R.drawable.ic_home),
        AppResourceEntry("Drawable", "ic_flags", "Supplied MetaTools Flags XML icon", R.drawable.ic_flags),
        AppResourceEntry("Drawable", "ic_tools", "Supplied MetaTools Tools XML icon", R.drawable.ic_tools),
        AppResourceEntry("Drawable", "ic_profile", "Supplied MetaTools Profile XML icon", R.drawable.ic_profile),
        AppResourceEntry("Drawable", "ic_settings", "Supplied Settings XML icon", R.drawable.ic_settings),
        AppResourceEntry("Drawable", "inbox", "Supplied Direct Inbox XML icon", R.drawable.inbox),
        AppResourceEntry("Drawable", "inbox_unread", "Supplied Direct Unread Inbox XML icon", R.drawable.inbox_unread),
        AppResourceEntry("String", "app_name", context.getString(R.string.app_name)),
        AppResourceEntry("String", "tool_updater_studio_title", context.getString(R.string.tool_updater_studio_title)),
        AppResourceEntry("String", "tool_updater_studio_description", context.getString(R.string.tool_updater_studio_description)),
        AppResourceEntry("String", "tool_backup_merge_title", context.getString(R.string.tool_backup_merge_title)),
        AppResourceEntry("String", "tool_backup_merge_description", context.getString(R.string.tool_backup_merge_description)),
        AppResourceEntry("XML", "file_paths.xml", "FileProvider safe app-private sharing paths"),
        AppResourceEntry("XML", "backup_rules.xml", "Android Auto Backup rules"),
        AppResourceEntry("XML", "data_extraction_rules.xml", "Android 12+ device transfer rules")
    )

    // ---- Storage Analyzer (strictly MetaTools-accessible folders) ----
    fun analyzeAppStorage(context: Context): List<StorageBucketInfo> {
        val dbDir = context.getDatabasePath(DirectLocalDatabase.DB_NAME).parentFile
        return listOf(
            folderStats("App Cache", "cacheDir/", context.cacheDir, clearable = true),
            folderStats("Advanced Tools Data", "files/advanced_tools/", AdvancedToolsStore.baseDir(context)),
            folderStats("Direct Media", "files/direct_media/", DirectMediaManager.mediaDir(context)),
            folderStats("Direct Voice Notes", "files/direct_voice/", DirectMediaManager.voiceDir(context)),
            folderStats("Direct Backups", "files/direct_backups/", DirectMediaManager.backupsDir(context)),
            folderStats("Databases (Room)", "databases/", dbDir),
            folderStats("All App Files", "filesDir/", context.filesDir)
        )
    }

    private fun folderStats(label: String, pathHint: String, dir: File?, clearable: Boolean = false): StorageBucketInfo {
        if (dir == null || !dir.exists()) return StorageBucketInfo(label, pathHint, 0L, 0, clearable)
        var totalBytes = 0L
        var count = 0
        dir.walkTopDown().filter { it.isFile }.forEach {
            totalBytes += it.length()
            count++
        }
        return StorageBucketInfo(label, pathHint, totalBytes, count, clearable)
    }
}
