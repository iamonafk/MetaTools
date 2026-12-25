package com.example.data

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileOutputStream

data class LocalProfileData(
    val displayName: String = "",
    val username: String = "",
    val avatarFilePath: String? = null,
    val avatarPresetIndex: Int = 0
)

/**
 * Local-only profile customization store. Persists display name, optional username/handle,
 * chosen avatar icon preset, and optional photo copied into app-private storage (zero broad permissions).
 */
object LocalProfileStore {
    private const val PREFS_NAME = "metatools_local_profile"
    private const val KEY_DISPLAY_NAME = "display_name"
    private const val KEY_USERNAME = "username"
    private const val KEY_AVATAR_PATH = "avatar_file_path"
    private const val KEY_AVATAR_PRESET = "avatar_preset_index"

    private val _profile = MutableStateFlow(LocalProfileData())
    val profile: StateFlow<LocalProfileData> = _profile.asStateFlow()

    @Volatile
    private var loaded = false

    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val savedPath = prefs.getString(KEY_AVATAR_PATH, null)?.takeIf { File(it).exists() }
            _profile.value = LocalProfileData(
                displayName = prefs.getString(KEY_DISPLAY_NAME, "") ?: "",
                username = prefs.getString(KEY_USERNAME, "") ?: "",
                avatarFilePath = savedPath,
                avatarPresetIndex = prefs.getInt(KEY_AVATAR_PRESET, 0)
            )
            loaded = true
        }
    }

    fun updateProfile(
        context: Context,
        displayName: String,
        username: String,
        avatarPresetIndex: Int
    ) {
        val cleanName = displayName.trim().take(48)
        val cleanHandle = username.trim().removePrefix("@").take(32)
        val current = _profile.value
        val updated = current.copy(
            displayName = cleanName,
            username = cleanHandle,
            avatarPresetIndex = avatarPresetIndex
        )
        persist(context, updated)
    }

    fun saveAvatarFromUri(context: Context, uri: Uri): Boolean {
        return try {
            val appCtx = context.applicationContext
            val dir = File(appCtx.filesDir, "profile_avatar").apply { mkdirs() }
            val dest = File(dir, "avatar_${System.currentTimeMillis()}.jpg")
            appCtx.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            } ?: return false
            // Clean up previous avatar file if any
            _profile.value.avatarFilePath?.let { oldPath ->
                runCatching {
                    val f = File(oldPath)
                    if (f.exists() && f.absolutePath != dest.absolutePath) f.delete()
                }
            }
            persist(appCtx, _profile.value.copy(avatarFilePath = dest.absolutePath))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun clearCustomAvatar(context: Context) {
        _profile.value.avatarFilePath?.let { oldPath ->
            runCatching { File(oldPath).delete() }
        }
        persist(context, _profile.value.copy(avatarFilePath = null))
    }

    private fun persist(context: Context, data: LocalProfileData) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_DISPLAY_NAME, data.displayName)
            .putString(KEY_USERNAME, data.username)
            .putString(KEY_AVATAR_PATH, data.avatarFilePath)
            .putInt(KEY_AVATAR_PRESET, data.avatarPresetIndex)
            .apply()
        _profile.value = data
        loaded = true
    }

    fun readAppVersionName(context: Context): String {
        return try {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, 0)
            }
            info.versionName?.takeIf { it.isNotBlank() } ?: "1.0"
        } catch (_: Exception) {
            "1.0"
        }
    }
}
