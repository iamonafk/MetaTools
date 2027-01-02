package com.example.data.flagsdesign

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.example.model.FdGalleryFilter
import com.example.model.FdGalleryPhoto
import com.example.model.FdGallerySort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

enum class GalleryPermissionState {
    GRANTED_FULL,
    GRANTED_PARTIAL,
    DENIED
}

/**
 * Queries Android MediaStore directly without copying or duplicating device images.
 * Supports Android 14+ partial access, full media access, and zero-permission Photo Picker fallback.
 */
object FlagsDesignGalleryRepository {

    fun checkPermissionState(context: Context): GalleryPermissionState {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                val full = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
                val partial = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
                when {
                    full -> GalleryPermissionState.GRANTED_FULL
                    partial -> GalleryPermissionState.GRANTED_PARTIAL
                    else -> GalleryPermissionState.DENIED
                }
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED) {
                    GalleryPermissionState.GRANTED_FULL
                } else GalleryPermissionState.DENIED
            }
            else -> {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED) {
                    GalleryPermissionState.GRANTED_FULL
                } else GalleryPermissionState.DENIED
            }
        }
    }

    fun requiredPermissions(): Array<String> = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        )
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES
        )
        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    suspend fun queryPhotos(
        context: Context,
        maxItems: Int = 600
    ): List<FdGalleryPhoto> = withContext(Dispatchers.IO) {
        if (checkPermissionState(context) == GalleryPermissionState.DENIED) return@withContext emptyList()
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
            MediaStore.Images.Media.MIME_TYPE,
            MediaStore.Images.Media.RELATIVE_PATH
        )
        val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"
        val results = ArrayList<FdGalleryPhoto>(128)
        runCatching {
            context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                sortOrder
            )?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = c.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME)
                val bucketCol = c.getColumnIndex(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
                val dateCol = c.getColumnIndex(MediaStore.Images.Media.DATE_ADDED)
                val sizeCol = c.getColumnIndex(MediaStore.Images.Media.SIZE)
                val wCol = c.getColumnIndex(MediaStore.Images.Media.WIDTH)
                val hCol = c.getColumnIndex(MediaStore.Images.Media.HEIGHT)
                val mimeCol = c.getColumnIndex(MediaStore.Images.Media.MIME_TYPE)
                val relCol = c.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)

                while (c.moveToNext() && results.size < maxItems) {
                    val id = c.getLong(idCol)
                    val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id).toString()
                    val name = if (nameCol >= 0) c.getString(nameCol) ?: "image_$id" else "image_$id"
                    val folder = if (bucketCol >= 0) c.getString(bucketCol) ?: "Gallery" else "Gallery"
                    val rel = if (relCol >= 0) c.getString(relCol).orEmpty() else ""
                    val lowerFolder = "$folder $rel $name".lowercase(Locale.ROOT)

                    results.add(
                        FdGalleryPhoto(
                            id = id,
                            uri = uri,
                            displayName = name,
                            folderName = folder,
                            dateAddedSec = if (dateCol >= 0) c.getLong(dateCol) else 0L,
                            sizeBytes = if (sizeCol >= 0) c.getLong(sizeCol) else 0L,
                            width = if (wCol >= 0) c.getInt(wCol) else 0,
                            height = if (hCol >= 0) c.getInt(hCol) else 0,
                            mimeType = if (mimeCol >= 0) c.getString(mimeCol) ?: "image/*" else "image/*",
                            isScreenshot = lowerFolder.contains("screenshot"),
                            isDownload = lowerFolder.contains("download"),
                            isCamera = lowerFolder.contains("dcim") || lowerFolder.contains("camera"),
                            isEdited = lowerFolder.contains("flagsdesign") || lowerFolder.contains("metatools") || lowerFolder.contains("edit")
                        )
                    )
                }
            }
        }
        results
    }

    fun filterAndSort(
        photos: List<FdGalleryPhoto>,
        filter: FdGalleryFilter,
        sort: FdGallerySort,
        query: String,
        selectedFolder: String?,
        favoriteUris: Set<String>,
        recentUris: List<String>
    ): List<FdGalleryPhoto> {
        val q = query.trim().lowercase(Locale.ROOT)
        val filtered = photos.filter { p ->
            val matchFilter = when (filter) {
                FdGalleryFilter.ALL -> true
                FdGalleryFilter.RECENT -> true
                FdGalleryFilter.ALBUMS, FdGalleryFilter.FOLDERS -> selectedFolder == null || p.folderName == selectedFolder
                FdGalleryFilter.FAVORITES -> p.uri in favoriteUris
                FdGalleryFilter.SCREENSHOTS -> p.isScreenshot
                FdGalleryFilter.DOWNLOADS -> p.isDownload
                FdGalleryFilter.CAMERA -> p.isCamera
                FdGalleryFilter.EDITED -> p.isEdited
                FdGalleryFilter.RECENTLY_USED -> p.uri in recentUris
            }
            val matchQuery = q.isEmpty() ||
                p.displayName.lowercase(Locale.ROOT).contains(q) ||
                p.folderName.lowercase(Locale.ROOT).contains(q)
            matchFilter && matchQuery
        }

        return when (sort) {
            FdGallerySort.DATE_DESC -> filtered.sortedByDescending { it.dateAddedSec }
            FdGallerySort.DATE_ASC -> filtered.sortedBy { it.dateAddedSec }
            FdGallerySort.NAME_ASC -> filtered.sortedBy { it.displayName.lowercase(Locale.ROOT) }
            FdGallerySort.SIZE_DESC -> filtered.sortedByDescending { it.sizeBytes }
            FdGallerySort.RESOLUTION_DESC -> filtered.sortedByDescending { it.width.toLong() * it.height.toLong() }
        }
    }
}
