package com.example.data.filemanager

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.ContextCompat

enum class StorageAccessLevel(val label: String) {
    ALL_FILES_ACCESS("All Files Access"),
    MEDIA_ACCESS("Media & Downloads Access"),
    LEGACY_STORAGE("Full Legacy Storage"),
    SAF_AND_WORKSPACE("Limited Access")
}

data class StorageAccessStatus(
    val level: StorageAccessLevel,
    val hasAllFilesAccess: Boolean,
    val hasLegacyReadWrite: Boolean,
    val hasMediaImages: Boolean,
    val hasMediaVideo: Boolean,
    val hasMediaAudio: Boolean,
    val canBrowseDeviceRoot: Boolean,
    val needsAllFilesSettingsFlow: Boolean,
    val explanation: String,
    val policyNote: String
) {
    val hasAnyMediaPermission: Boolean
        get() = hasMediaImages || hasMediaVideo || hasMediaAudio || hasLegacyReadWrite || hasAllFilesAccess
}

/**
 * Honest Android storage permission inspector and official Settings launcher.
 * Never bypasses Android scoped storage restrictions or pretends permission is granted.
 */
object FileManagerPermissionHelper {

    fun inspectStatus(context: Context): StorageAccessStatus {
        val sdk = Build.VERSION.SDK_INT
        val allFiles = if (sdk >= Build.VERSION_CODES.R) {
            runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)
        } else false

        val legacyRead = ContextCompat.checkSelfPermission(
            context, Manifest.permission.READ_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
        val legacyWrite = if (sdk <= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        } else allFiles

        val mediaImages = if (sdk >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
        } else legacyRead || allFiles

        val mediaVideo = if (sdk >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
        } else legacyRead || allFiles

        val mediaAudio = if (sdk >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
        } else legacyRead || allFiles

        val deviceRootReadable = runCatching {
            val root = Environment.getExternalStorageDirectory()
            root != null && root.exists() && root.canRead() && root.listFiles() != null
        }.getOrDefault(false)

        return when {
            sdk >= Build.VERSION_CODES.R && allFiles -> StorageAccessStatus(
                level = StorageAccessLevel.ALL_FILES_ACCESS,
                hasAllFilesAccess = true,
                hasLegacyReadWrite = true,
                hasMediaImages = true,
                hasMediaVideo = true,
                hasMediaAudio = true,
                canBrowseDeviceRoot = deviceRootReadable,
                needsAllFilesSettingsFlow = false,
                explanation = "Android All Files Access is granted. MetaTools automatically discovers device storage volumes, Downloads, Documents, media, backups, and archives.",
                policyNote = "Manage or revoke anytime in Android Settings → Special app access → All files access."
            )
            sdk < Build.VERSION_CODES.R && legacyRead -> StorageAccessStatus(
                level = StorageAccessLevel.LEGACY_STORAGE,
                hasAllFilesAccess = false,
                hasLegacyReadWrite = legacyRead && legacyWrite,
                hasMediaImages = true,
                hasMediaVideo = true,
                hasMediaAudio = true,
                canBrowseDeviceRoot = deviceRootReadable,
                needsAllFilesSettingsFlow = false,
                explanation = "Device storage permission is granted on Android ${Build.VERSION.RELEASE}. Accessible folders and files are scanned automatically.",
                policyNote = "Manage anytime in Android App Settings → Permissions."
            )
            mediaImages || mediaVideo || mediaAudio -> StorageAccessStatus(
                level = StorageAccessLevel.MEDIA_ACCESS,
                hasAllFilesAccess = false,
                hasLegacyReadWrite = false,
                hasMediaImages = mediaImages,
                hasMediaVideo = mediaVideo,
                hasMediaAudio = mediaAudio,
                canBrowseDeviceRoot = deviceRootReadable,
                needsAllFilesSettingsFlow = sdk >= Build.VERSION_CODES.R,
                explanation = "MediaStore discovery is active for images, videos, audio, and Downloads. Grant All Files Access to browse non-media folders (JSON, XML, backups, APKs, archives) automatically without importing manually.",
                policyNote = "Non-media directories require either All Files Access (Android 11+) or SAF folder grants."
            )
            else -> StorageAccessStatus(
                level = StorageAccessLevel.SAF_AND_WORKSPACE,
                hasAllFilesAccess = false,
                hasLegacyReadWrite = false,
                hasMediaImages = false,
                hasMediaVideo = false,
                hasMediaAudio = false,
                canBrowseDeviceRoot = deviceRootReadable,
                needsAllFilesSettingsFlow = sdk >= Build.VERSION_CODES.R,
                explanation = "Broad storage permission is not yet granted. Grant All Files Access (or Media Access) to automatically discover existing files on your device instead of importing them manually.",
                policyNote = "All scanning stays strictly on-device. Note: Google Play requires a core-functionality declaration for MANAGE_EXTERNAL_STORAGE."
            )
        }
    }

    /**
     * Runtime permissions array appropriate for the current Android API level
     * when All Files Access is not granted or unavailable.
     */
    fun requiredRuntimeMediaPermissions(): Array<String> {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE
            )
            else -> arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            )
        }
    }

    /**
     * Opens Android's official All Files Access settings screen for MetaTools (API 30+),
     * falling back to the global All Files Access list or App Info page.
     */
    fun createAllFilesAccessIntent(context: Context): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val specific = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (specific.resolveActivity(context.packageManager) != null) return specific

            val general = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (general.resolveActivity(context.packageManager) != null) return general
        }
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun openAllFilesAccessSettings(context: Context): Boolean {
        return runCatching {
            context.startActivity(createAllFilesAccessIntent(context))
            true
        }.getOrDefault(false)
    }

    fun openAppDetailsSettings(context: Context): Boolean {
        return runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
