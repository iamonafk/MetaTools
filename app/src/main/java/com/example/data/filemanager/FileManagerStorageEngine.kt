package com.example.data.filemanager

import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import com.example.model.FmApkInfo
import com.example.model.FmArchiveEntry
import com.example.model.FmBatchRenameRule
import com.example.model.FmCategory
import com.example.model.FmCategoryBreakdown
import com.example.model.FmConflictPolicy
import com.example.model.FmDuplicateGroup
import com.example.model.FmFileInspection
import com.example.model.FmItem
import com.example.model.FmOrgRule
import com.example.model.FmStorageAnalysis
import com.example.model.FmStorageVolume
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Core local, device-storage, MediaStore & SAF (Storage Access Framework) File Manager engine.
 * - Uses real StatFs volumes & StorageManager (zero fabricated numbers).
 * - Automatically discovers Internal Storage, removable SD cards, public folders, MediaStore, SAF trees, and Workspace.
 * - Keeps directory listings & full scans fast (no per-file content sniff or per-folder list() on browse).
 * - Enforces atomic writes, Zip Slip blocking, decompression-bomb limits, and hash-verified duplicates.
 */
object FileManagerStorageEngine {

    const val MAX_EXTRACT_TOTAL_BYTES = 512L * 1024L * 1024L // 512 MB safety cap
    const val MAX_EXTRACT_ENTRIES = 10_000
    const val MAX_COMPRESS_RATIO = 120.0

    fun workspaceRoot(context: Context): File {
        val dir = File(context.filesDir, "file_manager")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun trashRoot(context: Context): File {
        val dir = File(workspaceRoot(context), ".trash")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun shareStagingRoot(context: Context): File {
        val dir = File(context.cacheDir, "fm_shares")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun ensureDefaultWorkspaceFolders(context: Context) {
        val root = workspaceRoot(context)
        listOf("Documents", "Downloads", "Backups", "Archives", "Images", "Audio", "Videos", "Exports", "Vault")
            .forEach { File(root, it).apply { if (!exists()) mkdirs() } }
        trashRoot(context)
    }

    /**
     * Queries real device storage volumes via StatFs & StorageManager (no fabricated values).
     */
    fun getStorageVolumes(context: Context, safTreeUris: List<String>): List<FmStorageVolume> {
        val result = mutableListOf<FmStorageVolume>()
        val seenRoots = mutableSetOf<String>()

        // 1. Primary Internal Shared Storage (/storage/emulated/0 when accessible)
        val access = FileManagerPermissionHelper.inspectStatus(context)
        val primaryRoot = runCatching { Environment.getExternalStorageDirectory() }.getOrNull()
        val statDir = primaryRoot?.takeIf { it.exists() } ?: Environment.getDataDirectory()
        runCatching {
            val stat = StatFs(statDir.path)
            val total = stat.totalBytes
            val avail = stat.availableBytes
            val used = (total - avail).coerceAtLeast(0L)
            val rootPath = if (access.canBrowseDeviceRoot && primaryRoot != null) {
                primaryRoot.absolutePath
            } else {
                workspaceRoot(context).absolutePath
            }
            seenRoots.add(rootPath)
            result.add(
                FmStorageVolume(
                    id = "internal_storage",
                    label = "Internal Storage",
                    rootPath = rootPath,
                    isRemovable = false,
                    isSafTree = false,
                    totalBytes = total,
                    availableBytes = avail,
                    usedBytes = used,
                    accessible = access.canBrowseDeviceRoot,
                    note = if (access.canBrowseDeviceRoot) {
                        "${primaryRoot?.absolutePath ?: "/storage/emulated/0"} • Auto-discovery active"
                    } else {
                        "Grant All Files Access to browse device folders directly"
                    }
                )
            )
        }

        // 2. Removable / secondary volumes via StorageManager (API 30+ directory)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val sm = context.getSystemService(StorageManager::class.java)
                sm?.storageVolumes?.forEachIndexed { idx, vol ->
                    if (vol.isPrimary) return@forEachIndexed
                    val dir = vol.directory ?: return@forEachIndexed
                    if (!dir.exists() || !seenRoots.add(dir.absolutePath)) return@forEachIndexed
                    val stat = runCatching { StatFs(dir.path) }.getOrNull()
                    val total = stat?.totalBytes ?: 0L
                    val avail = stat?.availableBytes ?: 0L
                    val used = (total - avail).coerceAtLeast(0L)
                    val desc = runCatching { vol.getDescription(context) }.getOrNull()?.takeIf { it.isNotBlank() }
                        ?: if (vol.isRemovable) "SD Card" else "External Volume ${idx + 1}"
                    result.add(
                        FmStorageVolume(
                            id = "sm_vol_${vol.uuid ?: idx}",
                            label = desc,
                            rootPath = dir.absolutePath,
                            isRemovable = vol.isRemovable,
                            isSafTree = false,
                            totalBytes = total,
                            availableBytes = avail,
                            usedBytes = used,
                            accessible = dir.canRead(),
                            note = if (dir.canRead()) "${dir.absolutePath} • Readable" else "Grant folder access to browse"
                        )
                    )
                }
            }
        }

        // 3. Fallback removable external app-specific storage volumes
        runCatching {
            val extDirs = context.getExternalFilesDirs(null)
            extDirs.forEachIndexed { idx, dir ->
                if (dir != null && dir.exists() && seenRoots.add(dir.absolutePath)) {
                    val isRemovable = runCatching { Environment.isExternalStorageRemovable(dir) }.getOrDefault(false)
                    if (isRemovable || idx > 0) {
                        val stat = StatFs(dir.path)
                        val total = stat.totalBytes
                        val avail = stat.availableBytes
                        val used = (total - avail).coerceAtLeast(0L)
                        result.add(
                            FmStorageVolume(
                                id = "ext_vol_$idx",
                                label = if (isRemovable) "SD Card (App Folder)" else "External Volume ${idx + 1}",
                                rootPath = dir.absolutePath,
                                isRemovable = isRemovable,
                                isSafTree = false,
                                totalBytes = total,
                                availableBytes = avail,
                                usedBytes = used,
                                accessible = dir.canRead(),
                                note = if (dir.canRead()) "App-accessible removable storage" else "Grant folder access via SAF"
                            )
                        )
                    }
                }
            }
        }

        // 4. MetaTools private workspace (always accessible)
        val ws = workspaceRoot(context)
        if (seenRoots.add(ws.absolutePath)) {
            runCatching {
                val stat = StatFs(ws.path)
                val total = stat.totalBytes
                val avail = stat.availableBytes
                result.add(
                    FmStorageVolume(
                        id = "metatools_workspace",
                        label = "MetaTools Workspace",
                        rootPath = ws.absolutePath,
                        isRemovable = false,
                        isSafTree = false,
                        totalBytes = total,
                        availableBytes = avail,
                        usedBytes = (total - avail).coerceAtLeast(0L),
                        accessible = true,
                        note = "App-private storage for exports, Trash & organized backups"
                    )
                )
            }
        }

        // 5. Persisted SAF DocumentTree folders granted by the user
        val persisted = runCatching { context.contentResolver.persistedUriPermissions.map { it.uri.toString() }.toSet() }
            .getOrDefault(emptySet())
        safTreeUris.distinct().forEach { uriStr ->
            val uri = Uri.parse(uriStr)
            val doc = runCatching { DocumentFile.fromTreeUri(context, uri) }.getOrNull()
            val hasPerm = uriStr in persisted && doc != null && doc.canRead()
            val label = doc?.name?.takeIf { it.isNotBlank() }
                ?: uri.lastPathSegment?.substringAfterLast(':')?.substringAfterLast('/')
                ?: "Granted Folder"
            result.add(
                FmStorageVolume(
                    id = "saf_${uriStr.hashCode()}",
                    label = label,
                    rootPath = uriStr,
                    isRemovable = false,
                    isSafTree = true,
                    totalBytes = 0L,
                    availableBytes = 0L,
                    usedBytes = 0L,
                    accessible = hasPerm,
                    note = if (hasPerm) "SAF folder access active" else "Permission revoked — tap to grant again"
                )
            )
        }

        return result
    }

    /**
     * Real accessible public system folders (Downloads, Documents, Pictures, Movies, Music, DCIM)
     * plus MetaTools Workspace Backups & Trash.
     */
    fun listExternalQuickLocations(context: Context): List<FmItem> {
        val out = mutableListOf<FmItem>()
        val candidates = listOf(
            "Downloads" to Environment.DIRECTORY_DOWNLOADS,
            "Documents" to Environment.DIRECTORY_DOCUMENTS,
            "Pictures" to Environment.DIRECTORY_PICTURES,
            "Movies" to Environment.DIRECTORY_MOVIES,
            "Music" to Environment.DIRECTORY_MUSIC,
            "DCIM" to Environment.DIRECTORY_DCIM
        )
        candidates.forEach { (label, dirType) ->
            val pubDir = runCatching { Environment.getExternalStoragePublicDirectory(dirType) }.getOrNull()
            if (pubDir != null && pubDir.exists() && pubDir.canRead()) {
                out.add(
                    FmItem(
                        id = "quick:${pubDir.absolutePath}",
                        name = label,
                        pathOrUri = pubDir.absolutePath,
                        parentPathOrUri = pubDir.parent ?: "",
                        isSafUri = false,
                        isDirectory = true,
                        lastModifiedMs = pubDir.lastModified(),
                        mimeType = "vnd.android.document/directory",
                        isWritable = pubDir.canWrite()
                    )
                )
            }
        }
        val ws = workspaceRoot(context)
        val backupsDir = File(ws, "Backups").apply { if (!exists()) mkdirs() }
        out.add(
            FmItem(
                id = "quick:${backupsDir.absolutePath}",
                name = "Backups",
                pathOrUri = backupsDir.absolutePath,
                parentPathOrUri = ws.absolutePath,
                isSafUri = false,
                isDirectory = true,
                lastModifiedMs = backupsDir.lastModified(),
                mimeType = "vnd.android.document/directory",
                isWritable = true
            )
        )
        return out
    }

    /**
     * Lists a local directory safely without loading file contents into memory.
     */
    fun listLocalDirectory(dir: File, showHidden: Boolean = false): List<FmItem> {
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        val children = dir.listFiles() ?: return emptyList()
        return children.mapNotNull { file ->
            if (!showHidden && file.name.startsWith(".")) return@mapNotNull null
            toFmItem(file)
        }
    }

    /**
     * Fast metadata-only conversion without reading file bytes or enumerating subfolders on the hot path.
     * Deep content sniffing & folder sizing are deferred to inspectFile() and calculateFolderSize().
     */
    fun toFmItem(file: File, includeChildCount: Boolean = false, inspectSnippet: Boolean = false): FmItem {
        val isDir = file.isDirectory
        val name = file.name
        val ext = if (isDir) "" else FileManagerFormatIntelligence.extensionOf(name)
        val mime = if (isDir) "vnd.android.document/directory" else FileManagerFormatIntelligence.guessMimeType(name)
        val category = if (isDir) FmCategory.ALL else FileManagerFormatIntelligence.categoryFor(name, mime, file.parent ?: "")
        val snippet = if (inspectSnippet && !isDir && (ext == "json" || ext == "ibackup") && file.length() in 1..256_000L) {
            runCatching {
                val buf = ByteArray(minOf(4096, file.length().toInt()))
                FileInputStream(file).use { it.read(buf) }
                String(buf, Charsets.UTF_8)
            }.getOrDefault("")
        } else ""
        val (isBackup, backupLabel, hasQe) = if (!isDir) {
            FileManagerFormatIntelligence.detectBackupMetadata(name, snippet)
        } else Triple(false, null, false)
        val resolvedCategory = if (isBackup && category == FmCategory.OTHER) FmCategory.BACKUPS else category
        val childCount = if (isDir && includeChildCount) runCatching { file.list()?.size }.getOrNull() else null
        return FmItem(
            id = "local:${file.absolutePath}",
            name = name,
            pathOrUri = file.absolutePath,
            parentPathOrUri = file.parent ?: "",
            isSafUri = false,
            isDirectory = isDir,
            sizeBytes = if (isDir) 0L else file.length(),
            lastModifiedMs = file.lastModified(),
            createdMs = file.lastModified(),
            mimeType = mime,
            extension = ext,
            category = resolvedCategory,
            isHidden = name.startsWith("."),
            isWritable = file.canWrite(),
            childCount = childCount,
            isBackupFormat = isBackup,
            backupFormatLabel = backupLabel,
            hasQeOverridesKey = hasQe
        )
    }

    /**
     * Bounded iterative folder size calculator returning (fileCount, totalBytes).
     */
    fun calculateFolderSize(dir: File, maxEntries: Int = 50_000, isCancelled: () -> Boolean = { false }): Pair<Int, Long> {
        if (!dir.exists() || !dir.isDirectory) return 0 to 0L
        var files = 0
        var bytes = 0L
        var visited = 0
        val stack = ArrayDeque<File>()
        stack.add(dir)
        while (stack.isNotEmpty() && visited < maxEntries && !isCancelled()) {
            val cur = stack.removeLast()
            val children = cur.listFiles() ?: continue
            for (c in children) {
                visited++
                if (c.isDirectory) stack.add(c)
                else {
                    files++
                    bytes += c.length().coerceAtLeast(0L)
                }
                if (visited >= maxEntries || isCancelled()) break
            }
        }
        return files to bytes
    }

    /**
     * Lists a user-granted SAF tree or subfolder safely.
     */
    fun listSafDirectory(context: Context, uriString: String, showHidden: Boolean = false): Result<List<FmItem>> = runCatching {
        val uri = Uri.parse(uriString)
        val doc = DocumentFile.fromTreeUri(context, uri)
            ?: DocumentFile.fromSingleUri(context, uri)
            ?: error("Unable to open selected folder.")
        if (!doc.canRead()) error("Folder access permission is missing or was revoked.")
        doc.listFiles().mapNotNull { child ->
            val name = child.name ?: return@mapNotNull null
            if (!showHidden && name.startsWith(".")) return@mapNotNull null
            val isDir = child.isDirectory
            val ext = if (isDir) "" else FileManagerFormatIntelligence.extensionOf(name)
            val mime = child.type ?: if (isDir) "vnd.android.document/directory" else FileManagerFormatIntelligence.guessMimeType(name)
            val cat = if (isDir) FmCategory.ALL else FileManagerFormatIntelligence.categoryFor(name, mime, uriString)
            val (isBackup, backupLabel, _) = if (!isDir) FileManagerFormatIntelligence.detectBackupMetadata(name, "") else Triple(false, null, false)
            FmItem(
                id = "saf:${child.uri}",
                name = name,
                pathOrUri = child.uri.toString(),
                parentPathOrUri = uriString,
                isSafUri = true,
                isDirectory = isDir,
                sizeBytes = if (isDir) 0L else child.length(),
                lastModifiedMs = child.lastModified(),
                createdMs = child.lastModified(),
                mimeType = mime,
                extension = ext,
                category = cat,
                isHidden = name.startsWith("."),
                isWritable = child.canWrite(),
                isBackupFormat = isBackup,
                backupFormatLabel = backupLabel
            )
        }
    }

    /**
     * Automatically collects all accessible files across:
     * 1) Internal Shared Storage (/storage/emulated/0) when readable
     * 2) Secondary / removable volumes
     * 3) MetaTools private workspace
     * 4) Persisted SAF document trees
     * 5) MediaStore fallback (Images, Videos, Audio, Downloads) when broad root access is not granted
     */
    fun scanAllAccessibleFiles(
        context: Context,
        safTreeUris: List<String>,
        excludedPaths: Set<String> = emptySet(),
        includeHidden: Boolean = false,
        maxItems: Int = 25_000,
        isCancelled: () -> Boolean = { false }
    ): List<FmItem> {
        val collected = mutableListOf<FmItem>()
        val seenPaths = HashSet<String>(4096)
        val roots = mutableListOf<File>()

        val access = FileManagerPermissionHelper.inspectStatus(context)
        val primaryRoot = runCatching { Environment.getExternalStorageDirectory() }.getOrNull()
        if (access.canBrowseDeviceRoot && primaryRoot != null && primaryRoot.exists()) {
            roots.add(primaryRoot)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val sm = context.getSystemService(StorageManager::class.java)
                sm?.storageVolumes?.forEach { vol ->
                    val d = vol.directory
                    if (d != null && d.exists() && d.canRead() && !vol.isPrimary) {
                        roots.add(d)
                    }
                }
            }
        }
        roots.add(workspaceRoot(context))

        val stack = ArrayDeque<Pair<File, Int>>()
        roots.distinctBy { it.absolutePath }.forEach { stack.add(it to 0) }
        while (stack.isNotEmpty() && collected.size < maxItems && !isCancelled()) {
            val (current, depth) = stack.removeLast()
            val curPath = current.absolutePath
            if (curPath in excludedPaths) continue
            // Skip Android/data & Android/obb restricted dirs unless explicitly readable at depth <= 2
            if (curPath.endsWith("/Android/data") || curPath.endsWith("/Android/obb")) continue
            if (depth > 14) continue
            val children = runCatching { current.listFiles() }.getOrNull() ?: continue
            for (child in children) {
                if (isCancelled() || collected.size >= maxItems) break
                val name = child.name
                if (!includeHidden && name.startsWith(".")) continue
                val cp = child.absolutePath
                if (cp in excludedPaths) continue
                if (!seenPaths.add(cp)) continue
                collected.add(toFmItem(child, includeChildCount = false, inspectSnippet = false))
                if (child.isDirectory) stack.add(child to (depth + 1))
            }
        }

        // Automatically supplement from MediaStore when broad root access is unavailable
        if (!access.canBrowseDeviceRoot) {
            listOf(
                FmCategory.DOWNLOADS,
                FmCategory.IMAGES,
                FmCategory.VIDEOS,
                FmCategory.AUDIO
            ).forEach { cat ->
                if (isCancelled() || collected.size >= maxItems) return@forEach
                queryMediaStoreCategory(context, cat, limit = 500).forEach { msItem ->
                    if (collected.size < maxItems && seenPaths.add(msItem.pathOrUri)) {
                        collected.add(msItem)
                    }
                }
            }
        }

        // Scan persisted SAF trees (depth 4)
        safTreeUris.forEach { treeUri ->
            if (isCancelled() || collected.size >= maxItems || treeUri in excludedPaths) return@forEach
            runCatching {
                val root = DocumentFile.fromTreeUri(context, Uri.parse(treeUri)) ?: return@runCatching
                if (!root.canRead()) return@runCatching
                val q = ArrayDeque<Pair<DocumentFile, Int>>()
                q.add(root to 0)
                while (q.isNotEmpty() && collected.size < maxItems && !isCancelled()) {
                    val (node, depth) = q.removeFirst()
                    if (depth > 4) continue
                    for (child in node.listFiles()) {
                        if (isCancelled() || collected.size >= maxItems) break
                        val name = child.name ?: continue
                        if (!includeHidden && name.startsWith(".")) continue
                        val cUri = child.uri.toString()
                        if (cUri in excludedPaths || !seenPaths.add(cUri)) continue
                        val isDir = child.isDirectory
                        val mime = child.type ?: if (isDir) "vnd.android.document/directory" else FileManagerFormatIntelligence.guessMimeType(name)
                        val ext = if (isDir) "" else FileManagerFormatIntelligence.extensionOf(name)
                        val cat = if (isDir) FmCategory.ALL else FileManagerFormatIntelligence.categoryFor(name, mime, cUri)
                        val (isBackup, backupLabel, _) = if (!isDir) FileManagerFormatIntelligence.detectBackupMetadata(name, "") else Triple(false, null, false)
                        collected.add(
                            FmItem(
                                id = "saf:$cUri",
                                name = name,
                                pathOrUri = cUri,
                                parentPathOrUri = node.uri.toString(),
                                isSafUri = true,
                                isDirectory = isDir,
                                sizeBytes = if (isDir) 0L else child.length(),
                                lastModifiedMs = child.lastModified(),
                                createdMs = child.lastModified(),
                                mimeType = mime,
                                extension = ext,
                                category = cat,
                                isHidden = name.startsWith("."),
                                isWritable = child.canWrite(),
                                isBackupFormat = isBackup,
                                backupFormatLabel = backupLabel
                            )
                        )
                        if (isDir) q.add(child to (depth + 1))
                    }
                }
            }
        }
        return collected
    }

    /**
     * Safe read-only MediaStore summary query for zero-permission/already-permitted media categories.
     * Never throws or fabricates values when unavailable.
     */
    fun queryMediaStoreCategory(context: Context, category: FmCategory, limit: Int = 200): List<FmItem> {
        val collection: Uri = when (category) {
            FmCategory.IMAGES -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            FmCategory.VIDEOS -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            FmCategory.AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            FmCategory.DOWNLOADS -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Downloads.EXTERNAL_CONTENT_URI
            } else {
                MediaStore.Files.getContentUri("external")
            }
            else -> return emptyList()
        }
        val projection = buildList {
            add(MediaStore.MediaColumns._ID)
            add(MediaStore.MediaColumns.DISPLAY_NAME)
            add(MediaStore.MediaColumns.SIZE)
            add(MediaStore.MediaColumns.DATE_MODIFIED)
            add(MediaStore.MediaColumns.MIME_TYPE)
            if (category == FmCategory.VIDEOS || category == FmCategory.AUDIO) add(MediaStore.MediaColumns.DURATION)
            if (category == FmCategory.IMAGES || category == FmCategory.VIDEOS) {
                add(MediaStore.MediaColumns.WIDTH)
                add(MediaStore.MediaColumns.HEIGHT)
            }
        }.toTypedArray()
        val out = mutableListOf<FmItem>()
        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                null,
                null,
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(MediaStore.MediaColumns._ID)
                val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val modIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                val mimeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                val durIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DURATION)
                val wIdx = cursor.getColumnIndex(MediaStore.MediaColumns.WIDTH)
                val hIdx = cursor.getColumnIndex(MediaStore.MediaColumns.HEIGHT)
                while (cursor.moveToNext() && out.size < limit) {
                    val id = if (idIdx >= 0) cursor.getLong(idIdx) else continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) ?: "item_$id" else "item_$id"
                    val uri = ContentUris.withAppendedId(collection, id)
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) ?: FileManagerFormatIntelligence.guessMimeType(name) else FileManagerFormatIntelligence.guessMimeType(name)
                    out.add(
                        FmItem(
                            id = "ms:$uri",
                            name = name,
                            pathOrUri = uri.toString(),
                            parentPathOrUri = collection.toString(),
                            isSafUri = true,
                            isDirectory = false,
                            sizeBytes = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L,
                            lastModifiedMs = if (modIdx >= 0) cursor.getLong(modIdx) * 1000L else 0L,
                            createdMs = if (modIdx >= 0) cursor.getLong(modIdx) * 1000L else 0L,
                            mimeType = mime,
                            extension = FileManagerFormatIntelligence.extensionOf(name),
                            category = category,
                            isWritable = false,
                            mediaDurationMs = if (durIdx >= 0) cursor.getLong(durIdx) else null,
                            imageWidth = if (wIdx >= 0) cursor.getInt(wIdx) else null,
                            imageHeight = if (hIdx >= 0) cursor.getInt(hIdx) else null
                        )
                    )
                }
            }
        }
        return out
    }

    // --- File Operations (Local & SAF) ---

    fun createFolder(context: Context, parentPathOrUri: String, isSafParent: Boolean, rawName: String): Result<String> = runCatching {
        val parts = rawName.split('/').map { FileManagerFormatIntelligence.sanitizeFileName(it) }.filter { it.isNotBlank() }
        require(parts.isNotEmpty()) { "Enter a valid folder name." }
        if (isSafParent) {
            var current = DocumentFile.fromTreeUri(context, Uri.parse(parentPathOrUri))
                ?: error("Cannot access target folder.")
            require(current.canWrite()) { "Write permission denied for this folder." }
            parts.forEach { seg ->
                current = current.findFile(seg)?.takeIf { it.isDirectory }
                    ?: current.createDirectory(seg)
                    ?: error("Failed to create folder '$seg'.")
            }
            current.uri.toString()
        } else {
            val base = File(parentPathOrUri)
            require(base.exists() && base.isDirectory) { "Parent folder does not exist." }
            var current = base
            parts.forEach { seg ->
                val next = FileManagerFormatIntelligence.resolveSafeChild(current, seg)
                    ?: error("Invalid folder name '$seg'.")
                if (!next.exists() && !next.mkdirs()) error("Failed to create folder '$seg'.")
                current = next
            }
            current.absolutePath
        }
    }

    fun uniqueChildFile(parent: File, desiredName: String): File {
        val clean = FileManagerFormatIntelligence.sanitizeFileName(desiredName)
        var candidate = File(parent, clean)
        if (!candidate.exists()) return candidate
        val ext = FileManagerFormatIntelligence.extensionOf(clean)
        val stem = if (ext.isNotEmpty()) clean.substringBeforeLast('.') else clean
        var n = 1
        while (candidate.exists()) {
            val nextName = if (ext.isNotEmpty()) "$stem ($n).$ext" else "$stem ($n)"
            candidate = File(parent, nextName)
            n++
        }
        return candidate
    }

    fun copyFileSafe(
        context: Context,
        source: FmItem,
        destDirLocal: File,
        policy: FmConflictPolicy = FmConflictPolicy.AUTO_RENAME,
        targetNameOverride: String? = null
    ): Result<File> = runCatching {
        if (!destDirLocal.exists()) destDirLocal.mkdirs()
        val desiredName = FileManagerFormatIntelligence.sanitizeFileName(targetNameOverride ?: source.name)
        var target = FileManagerFormatIntelligence.resolveSafeChild(destDirLocal, desiredName)
            ?: error("Invalid destination file name.")
        if (target.exists()) {
            when (policy) {
                FmConflictPolicy.SKIP -> error("Skipped: '${target.name}' already exists.")
                FmConflictPolicy.AUTO_RENAME -> target = uniqueChildFile(destDirLocal, desiredName)
                FmConflictPolicy.REPLACE, FmConflictPolicy.ASK -> Unit
            }
        }
        val tmp = File(destDirLocal, ".tmp_${System.nanoTime()}_${target.name}")
        try {
            if (source.isDirectory) {
                require(!source.isSafUri) { "Copying SAF folders recursively is limited to individual files." }
                val srcFile = File(source.pathOrUri)
                srcFile.copyRecursively(target, overwrite = (policy == FmConflictPolicy.REPLACE))
                return@runCatching target
            }
            openInputStream(context, source).use { input ->
                BufferedOutputStream(FileOutputStream(tmp)).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                    output.flush()
                }
            }
            require(tmp.exists()) { "Temporary output was not created." }
            if (target.exists() && !target.delete()) error("Could not replace existing file '${target.name}'.")
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            require(target.exists()) { "Exported file verification failed." }
            target
        } catch (t: Throwable) {
            if (tmp.exists()) tmp.delete()
            throw t
        }
    }

    fun importUriToLocal(context: Context, uri: Uri, displayName: String, destDir: File): Result<File> = runCatching {
        if (!destDir.exists()) destDir.mkdirs()
        val safeTarget = uniqueChildFile(destDir, displayName)
        val tmp = File(destDir, ".import_${System.nanoTime()}_${safeTarget.name}")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                BufferedOutputStream(FileOutputStream(tmp)).use { out ->
                    input.copyTo(out, 64 * 1024)
                    out.flush()
                }
            } ?: error("Cannot read selected file URI.")
            require(tmp.exists()) { "Import failed: temporary file missing." }
            if (!tmp.renameTo(safeTarget)) {
                tmp.copyTo(safeTarget, overwrite = true)
                tmp.delete()
            }
            safeTarget
        } catch (t: Throwable) {
            if (tmp.exists()) tmp.delete()
            throw t
        }
    }

    fun writeBytesAtomic(target: File, bytes: ByteArray) {
        target.parentFile?.let { if (!it.exists()) it.mkdirs() }
        val tmp = File(target.parentFile ?: target, ".tmp_${System.nanoTime()}_${target.name}")
        try {
            FileOutputStream(tmp).use { it.write(bytes); it.flush() }
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        } catch (t: Throwable) {
            if (tmp.exists()) tmp.delete()
            throw t
        }
    }

    fun renameItem(context: Context, item: FmItem, newRawName: String): Result<String> = runCatching {
        val clean = FileManagerFormatIntelligence.sanitizeFileName(newRawName)
        require(clean.isNotBlank()) { "Name cannot be empty." }
        if (item.isSafUri) {
            val doc = DocumentFile.fromSingleUri(context, Uri.parse(item.pathOrUri))
                ?: error("Cannot access item.")
            require(doc.renameTo(clean)) { "SAF provider refused to rename '${item.name}'." }
            doc.uri.toString()
        } else {
            val src = File(item.pathOrUri)
            require(src.exists()) { "File does not exist." }
            val dst = File(src.parentFile ?: error("Missing parent folder."), clean)
            require(!dst.exists()) { "'$clean' already exists in this folder." }
            require(src.renameTo(dst)) { "Rename failed." }
            dst.absolutePath
        }
    }

    fun moveItemToTrash(context: Context, item: FmItem): Result<File> = runCatching {
        require(!item.isSafUri) { "SAF files require permanent deletion via the storage provider." }
        val src = File(item.pathOrUri)
        require(src.exists()) { "File does not exist." }
        val dest = uniqueChildFile(trashRoot(context), src.name)
        if (!src.renameTo(dest)) {
            src.copyRecursively(dest, overwrite = true)
            src.deleteRecursively()
        }
        dest
    }

    fun deletePermanently(context: Context, item: FmItem): Result<Boolean> = runCatching {
        if (item.isSafUri) {
            val doc = DocumentFile.fromSingleUri(context, Uri.parse(item.pathOrUri))
                ?: error("Cannot access document.")
            require(doc.delete()) { "Storage provider refused to delete '${item.name}'." }
            true
        } else {
            val file = File(item.pathOrUri)
            if (!file.exists()) return@runCatching true
            require(file.deleteRecursively()) { "Could not delete '${item.name}'." }
            true
        }
    }

    fun openInputStream(context: Context, item: FmItem): InputStream {
        return if (item.isSafUri) {
            context.contentResolver.openInputStream(Uri.parse(item.pathOrUri))
                ?: error("Unable to open stream for '${item.name}'.")
        } else {
            FileInputStream(File(item.pathOrUri))
        }
    }

    fun restoreFromTrash(context: Context, trashFile: File, originalPath: String): Result<File> = runCatching {
        require(trashFile.exists()) { "Trashed item no longer exists." }
        val original = File(originalPath)
        val parent = original.parentFile ?: workspaceRoot(context)
        if (!parent.exists()) parent.mkdirs()
        val target = if (original.exists()) uniqueChildFile(parent, original.name) else original
        if (!trashFile.renameTo(target)) {
            trashFile.copyRecursively(target, overwrite = false)
            trashFile.deleteRecursively()
        }
        target
    }

    fun getShareableUri(context: Context, item: FmItem): Result<Uri> = runCatching {
        if (item.isSafUri) {
            Uri.parse(item.pathOrUri)
        } else {
            val file = File(item.pathOrUri)
            val wsPrefix = workspaceRoot(context).canonicalPath + File.separator
            val extPrefix = runCatching { Environment.getExternalStorageDirectory().canonicalPath + File.separator }.getOrNull()
            val directAllowed = file.canonicalPath.startsWith(wsPrefix) ||
                (extPrefix != null && file.canonicalPath.startsWith(extPrefix))
            if (directAllowed) {
                runCatching {
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                }.getOrElse {
                    val staged = File(shareStagingRoot(context), FileManagerFormatIntelligence.sanitizeFileName(file.name))
                    file.copyTo(staged, overwrite = true)
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", staged)
                }
            } else {
                val staged = File(shareStagingRoot(context), FileManagerFormatIntelligence.sanitizeFileName(file.name))
                file.copyTo(staged, overwrite = true)
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", staged)
            }
        }
    }

    fun createFolderShortcut(context: Context, item: FmItem): Result<Boolean> = runCatching {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return@runCatching false
        val sm = context.getSystemService(android.content.pm.ShortcutManager::class.java)
            ?: return@runCatching false
        if (!sm.isRequestPinShortcutSupported) return@runCatching false
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            action = android.content.Intent.ACTION_VIEW
            putExtra("metatools_open_folder_path", item.pathOrUri)
            putExtra("metatools_open_folder_label", item.name)
            putExtra("metatools_open_folder_saf", item.isSafUri)
        } ?: return@runCatching false
        val shortcut = android.content.pm.ShortcutInfo.Builder(context, "fm_folder_${item.pathOrUri.hashCode()}")
            .setShortLabel(item.name.take(24).ifBlank { "Folder" })
            .setLongLabel("Open ${item.name} in MetaTools")
            .setIcon(android.graphics.drawable.Icon.createWithResource(context, com.example.R.drawable.ic_file_manager))
            .setIntent(launchIntent)
            .build()
        sm.requestPinShortcut(shortcut, null)
    }

    // --- Archive Manager (ZIP with Zip Slip & Decompression Bomb Protection) ---

    fun createZipArchive(
        context: Context,
        items: List<FmItem>,
        outputFile: File,
        compressionLevel: Int = Deflater.DEFAULT_COMPRESSION,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Result<File> = runCatching {
        require(items.isNotEmpty()) { "Select at least one file or folder to compress." }
        outputFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
        val tmp = File(outputFile.parentFile ?: outputFile, ".zip_tmp_${System.nanoTime()}.zip")
        try {
            ZipOutputStream(BufferedOutputStream(FileOutputStream(tmp))).use { zos ->
                zos.setLevel(compressionLevel.coerceIn(0, 9))
                val addedNames = mutableSetOf<String>()
                fun addStream(entryName: String, input: InputStream) {
                    var safeName = entryName.replace('\\', '/').trimStart('/')
                    if (!FileManagerFormatIntelligence.isSafeArchiveEntryName(safeName)) return
                    if (!addedNames.add(safeName)) safeName = "${System.nanoTime()}_$safeName"
                    zos.putNextEntry(ZipEntry(safeName))
                    input.copyTo(zos, 64 * 1024)
                    zos.closeEntry()
                }
                fun addLocalDir(dir: File, prefix: String) {
                    val children = dir.listFiles() ?: return
                    if (children.isEmpty()) {
                        zos.putNextEntry(ZipEntry("$prefix/"))
                        zos.closeEntry()
                    } else {
                        children.forEach { child ->
                            val rel = "$prefix/${child.name}"
                            if (child.isDirectory) addLocalDir(child, rel)
                            else FileInputStream(child).use { addStream(rel, it) }
                        }
                    }
                }
                items.forEachIndexed { idx, item ->
                    if (!item.isSafUri && item.isDirectory) {
                        addLocalDir(File(item.pathOrUri), item.name)
                    } else if (!item.isDirectory) {
                        openInputStream(context, item).use { addStream(item.name, it) }
                    }
                    onProgress(idx + 1, items.size)
                }
            }
            require(tmp.exists() && tmp.length() > 0L) { "Created archive is empty." }
            if (outputFile.exists()) outputFile.delete()
            if (!tmp.renameTo(outputFile)) {
                tmp.copyTo(outputFile, overwrite = true)
                tmp.delete()
            }
            outputFile
        } catch (t: Throwable) {
            if (tmp.exists()) tmp.delete()
            throw t
        }
    }

    fun inspectZipEntries(context: Context, archiveItem: FmItem): Result<List<FmArchiveEntry>> = runCatching {
        val entries = mutableListOf<FmArchiveEntry>()
        openInputStream(context, archiveItem).use { raw ->
            ZipInputStream(BufferedInputStream(raw)).use { zis ->
                var entry = zis.nextEntry
                var count = 0
                while (entry != null && count < MAX_EXTRACT_ENTRIES) {
                    val unsafe = !FileManagerFormatIntelligence.isSafeArchiveEntryName(entry.name)
                    entries.add(
                        FmArchiveEntry(
                            name = entry.name,
                            isDirectory = entry.isDirectory,
                            compressedBytes = entry.compressedSize.coerceAtLeast(0L),
                            uncompressedBytes = entry.size.coerceAtLeast(0L),
                            lastModifiedMs = entry.time,
                            crc = entry.crc,
                            isUnsafePath = unsafe
                        )
                    )
                    zis.closeEntry()
                    count++
                    entry = zis.nextEntry
                }
            }
        }
        entries
    }

    fun extractZipSafely(
        context: Context,
        archiveItem: FmItem,
        destDir: File,
        selectedEntryNames: Set<String>? = null
    ): Result<Int> = runCatching {
        if (!destDir.exists()) destDir.mkdirs()
        var extracted = 0
        var totalWritten = 0L
        openInputStream(context, archiveItem).use { raw ->
            ZipInputStream(BufferedInputStream(raw)).use { zis ->
                var entry = zis.nextEntry
                val buf = ByteArray(64 * 1024)
                var count = 0
                while (entry != null) {
                    count++
                    require(count <= MAX_EXTRACT_ENTRIES) { "Archive exceeds safe entry limit ($MAX_EXTRACT_ENTRIES)." }
                    val name = entry.name
                    if (selectedEntryNames == null || name in selectedEntryNames) {
                        require(FileManagerFormatIntelligence.isSafeArchiveEntryName(name)) {
                            "Blocked unsafe archive path '$name' (path traversal defense)."
                        }
                        val target = FileManagerFormatIntelligence.resolveSafeChild(destDir, name)
                            ?: error("Blocked extraction outside destination folder: '$name'.")
                        if (entry.isDirectory) {
                            target.mkdirs()
                        } else {
                            target.parentFile?.let { if (!it.exists()) it.mkdirs() }
                            var entryWritten = 0L
                            BufferedOutputStream(FileOutputStream(target)).use { out ->
                                while (true) {
                                    val r = zis.read(buf)
                                    if (r <= 0) break
                                    entryWritten += r
                                    totalWritten += r
                                    require(totalWritten <= MAX_EXTRACT_TOTAL_BYTES) {
                                        "Extraction stopped: exceeded 512 MB decompression safety limit."
                                    }
                                    if (entry.compressedSize > 0 && entryWritten > entry.compressedSize * MAX_COMPRESS_RATIO) {
                                        error("Blocked suspicious compression ratio on '$name'.")
                                    }
                                    out.write(buf, 0, r)
                                }
                            }
                            extracted++
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }
        extracted
    }

    fun verifyZipIntegrity(context: Context, archiveItem: FmItem): Result<Pair<Int, Long>> = runCatching {
        var entriesOk = 0
        var totalBytes = 0L
        val buf = ByteArray(32 * 1024)
        openInputStream(context, archiveItem).use { raw ->
            ZipInputStream(BufferedInputStream(raw)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    require(FileManagerFormatIntelligence.isSafeArchiveEntryName(entry.name)) {
                        "Unsafe path entry detected: ${entry.name}"
                    }
                    while (true) {
                        val r = zis.read(buf)
                        if (r <= 0) break
                        totalBytes += r
                        require(totalBytes <= MAX_EXTRACT_TOTAL_BYTES) { "Archive exceeds safe verification limit." }
                    }
                    entriesOk++
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }
        entriesOk to totalBytes
    }

    // --- Hashing, File Inspector & Metadata ---

    fun computeChecksums(context: Context, item: FmItem): Result<Map<String, String>> = runCatching {
        val sha256 = MessageDigest.getInstance("SHA-256")
        val sha1 = MessageDigest.getInstance("SHA-1")
        val md5 = MessageDigest.getInstance("MD5")
        val crc = CRC32()
        val buf = ByteArray(64 * 1024)
        openInputStream(context, item).use { input ->
            while (true) {
                val r = input.read(buf)
                if (r <= 0) break
                sha256.update(buf, 0, r)
                sha1.update(buf, 0, r)
                md5.update(buf, 0, r)
                crc.update(buf, 0, r)
            }
        }
        fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }
        mapOf(
            "SHA-256" to hex(sha256.digest()),
            "SHA-1" to hex(sha1.digest()),
            "MD5" to hex(md5.digest()),
            "CRC32" to "%08x".format(crc.value)
        )
    }

    fun inspectFile(context: Context, item: FmItem): FmFileInspection {
        if (item.isDirectory) {
            return FmFileInspection(item = item, detectedSignature = "Directory", permissionsText = if (item.isWritable) "Read / Write" else "Read-only")
        }
        val header = runCatching {
            openInputStream(context, item).use { input ->
                val buf = ByteArray(64)
                val n = input.read(buf)
                if (n <= 0) ByteArray(0) else buf.copyOf(n)
            }
        }.getOrDefault(ByteArray(0))

        val sig = FileManagerFormatIntelligence.detectSignature(header)
        val hexHeader = header.joinToString(" ") { "%02X".format(it) }
        val (risk, warn) = FileManagerFormatIntelligence.evaluateRiskAndMismatch(item.name, sig)
        val checks = computeChecksums(context, item).getOrDefault(emptyMap())

        var textPreview: String? = null
        var encoding: String? = null
        var lineCount: Int? = null
        var wordCount: Int? = null
        var charCount: Int? = null
        var isBackup = item.isBackupFormat
        var backupLabel = item.backupFormatLabel
        var hasQe = item.hasQeOverridesKey

        val textLike = item.category in setOf(FmCategory.TEXT, FmCategory.JSON, FmCategory.XML, FmCategory.CODE, FmCategory.BACKUPS) ||
            sig.contains("Text") || sig.contains("JSON") || sig.contains("XML")
        if (textLike && item.sizeBytes <= 2L * 1024L * 1024L) {
            runCatching {
                val bytes = openInputStream(context, item).use { it.readBytes() }
                encoding = when {
                    bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte() -> "UTF-8 BOM"
                    bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() -> "UTF-16 BE"
                    bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() -> "UTF-16 LE"
                    else -> "UTF-8"
                }
                val text = String(bytes, Charsets.UTF_8)
                charCount = text.length
                lineCount = if (text.isEmpty()) 0 else text.lines().size
                wordCount = if (text.isBlank()) 0 else text.trim().split(Regex("\\s+")).size
                textPreview = text.take(12_000)
                val meta = FileManagerFormatIntelligence.detectBackupMetadata(item.name, text.take(64_000))
                if (meta.first) {
                    isBackup = true
                    backupLabel = meta.second
                    hasQe = meta.third
                }
            }
        }

        var imgW: Int? = item.imageWidth
        var imgH: Int? = item.imageHeight
        if (item.category == FmCategory.IMAGES) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                openInputStream(context, item).use { BitmapFactory.decodeStream(it, null, opts) }
                if (opts.outWidth > 0 && opts.outHeight > 0) {
                    imgW = opts.outWidth
                    imgH = opts.outHeight
                }
            }
        }

        var pdfPages: Int? = null
        if (item.category == FmCategory.PDF) {
            runCatching {
                val pfd = if (item.isSafUri) {
                    context.contentResolver.openFileDescriptor(Uri.parse(item.pathOrUri), "r")
                } else {
                    ParcelFileDescriptor.open(File(item.pathOrUri), ParcelFileDescriptor.MODE_READ_ONLY)
                }
                pfd?.use { fd ->
                    PdfRenderer(fd).use { pdfPages = it.pageCount }
                }
            }
        }

        var mTitle: String? = null
        var mArtist: String? = null
        var mAlbum: String? = null
        var mBitrate: String? = null
        var mRes: String? = null
        var mDur: Long? = item.mediaDurationMs
        if (item.category == FmCategory.AUDIO || item.category == FmCategory.VIDEOS) {
            val mmr = MediaMetadataRetriever()
            runCatching {
                if (item.isSafUri) mmr.setDataSource(context, Uri.parse(item.pathOrUri))
                else mmr.setDataSource(item.pathOrUri)
                mTitle = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                mArtist = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                mAlbum = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()?.let {
                    mBitrate = "${it / 1000} kbps"
                }
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let {
                    mDur = it
                }
                val vw = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                val vh = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                if (!vw.isNullOrBlank() && !vh.isNullOrBlank()) mRes = "${vw}×${vh}"
            }
            runCatching { mmr.release() }
        }

        val apkInfo = if (item.category == FmCategory.APK && !item.isSafUri) inspectApk(context, File(item.pathOrUri)) else null

        val enrichedItem = item.copy(
            detectedFormatLabel = sig,
            signatureMismatch = risk,
            isSuspicious = risk,
            warningReason = warn,
            isBackupFormat = isBackup,
            backupFormatLabel = backupLabel,
            hasQeOverridesKey = hasQe,
            mediaDurationMs = mDur,
            imageWidth = imgW,
            imageHeight = imgH
        )

        return FmFileInspection(
            item = enrichedItem,
            sha256 = checks["SHA-256"].orEmpty(),
            sha1 = checks["SHA-1"].orEmpty(),
            md5 = checks["MD5"].orEmpty(),
            crc32 = checks["CRC32"].orEmpty(),
            hexHeader = hexHeader,
            encodingLabel = encoding,
            lineCount = lineCount,
            wordCount = wordCount,
            charCount = charCount,
            textPreview = textPreview,
            pdfPageCount = pdfPages,
            mediaTitle = mTitle,
            mediaArtist = mArtist,
            mediaAlbum = mAlbum,
            mediaBitrate = mBitrate,
            mediaResolution = mRes,
            permissionsText = buildString {
                append(if (item.isWritable) "Read / Write" else "Read-only")
                if (item.isHidden) append(" • Hidden")
                if (item.isSafUri) append(" • SAF Scoped")
            },
            apkInfo = apkInfo,
            detectedSignature = sig
        )
    }

    private fun inspectApk(context: Context, apkFile: File): FmApkInfo {
        return runCatching {
            val pm = context.packageManager
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_PERMISSIONS or PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_PERMISSIONS or PackageManager.GET_SIGNATURES
            }
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
            }
            val appInfo = info?.applicationInfo?.apply {
                sourceDir = apkFile.absolutePath
                publicSourceDir = apkFile.absolutePath
            }
            val label = appInfo?.let { runCatching { pm.getApplicationLabel(it).toString() }.getOrNull() }
            val vCode = info?.let {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) it.longVersionCode
                else @Suppress("DEPRECATION") it.versionCode.toLong()
            }
            val sigBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info?.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
            } else {
                @Suppress("DEPRECATION") info?.signatures?.firstOrNull()?.toByteArray()
            }
            val sigDigest = sigBytes?.let {
                MessageDigest.getInstance("SHA-256").digest(it).take(8).joinToString(":") { b -> "%02X".format(b) }
            }
            FmApkInfo(
                fileName = apkFile.name,
                fileSizeBytes = apkFile.length(),
                packageName = info?.packageName,
                appLabel = label,
                versionName = info?.versionName,
                versionCode = vCode,
                minSdk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) appInfo?.minSdkVersion else null,
                targetSdk = appInfo?.targetSdkVersion,
                permissionCount = info?.requestedPermissions?.size ?: 0,
                signatureDigest = sigDigest,
                notes = "Uninstalled APK archive. Installation always requires Android system consent."
            )
        }.getOrElse {
            FmApkInfo(
                fileName = apkFile.name,
                fileSizeBytes = apkFile.length(),
                packageName = null,
                appLabel = null,
                versionName = null,
                versionCode = null,
                minSdk = null,
                targetSdk = null,
                permissionCount = 0,
                signatureDigest = null,
                notes = "Could not parse APK manifest (${it.message ?: "invalid archive"})."
            )
        }
    }

    // --- Memory-Safe Image Loading & Transformations ---

    fun decodeSampledBitmap(context: Context, item: FmItem, maxDimPx: Int = 1080): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openInputStream(context, item).use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
        var sample = 1
        while (bounds.outWidth / sample > maxDimPx || bounds.outHeight / sample > maxDimPx) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        openInputStream(context, item).use { BitmapFactory.decodeStream(it, null, opts) }
    }.getOrNull()

    fun transformAndSaveImage(
        context: Context,
        item: FmItem,
        outputFile: File,
        rotateDegrees: Float = 0f,
        maxSizePx: Int = 0,
        format: Bitmap.CompressFormat = Bitmap.CompressFormat.JPEG,
        quality: Int = 90
    ): Result<File> = runCatching {
        val src = decodeSampledBitmap(context, item, maxDimPx = if (maxSizePx > 0) maxSizePx else 4096)
            ?: error("Could not decode image.")
        val processed = if (rotateDegrees % 360f != 0f) {
            val matrix = Matrix().apply { postRotate(rotateDegrees) }
            Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
        } else src
        outputFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
        val tmp = File(outputFile.parentFile ?: outputFile, ".img_tmp_${System.nanoTime()}")
        FileOutputStream(tmp).use { out ->
            processed.compress(format, quality.coerceIn(10, 100), out)
            out.flush()
        }
        if (processed !== src) processed.recycle()
        src.recycle()
        if (outputFile.exists()) outputFile.delete()
        if (!tmp.renameTo(outputFile)) {
            tmp.copyTo(outputFile, overwrite = true)
            tmp.delete()
        }
        outputFile
    }

    // --- Storage Analysis & Hash-Verified Duplicate Detection ---

    fun analyzeFiles(
        context: Context,
        items: List<FmItem>,
        largeThresholdBytes: Long = 5L * 1024L * 1024L,
        oldDaysThreshold: Long = 90L,
        isCancelled: () -> Boolean = { false }
    ): FmStorageAnalysis {
        val files = items.filter { !it.isDirectory }
        val folders = items.filter { it.isDirectory }
        val breakdownMap = mutableMapOf<FmCategory, Pair<Int, Long>>()
        files.forEach { f ->
            val cur = breakdownMap[f.category] ?: (0 to 0L)
            breakdownMap[f.category] = (cur.first + 1) to (cur.second + f.sizeBytes)
        }
        val breakdown = breakdownMap.entries
            .map { FmCategoryBreakdown(it.key, it.value.first, it.value.second) }
            .sortedByDescending { it.totalBytes }

        val large = files.filter { it.sizeBytes >= largeThresholdBytes }.sortedByDescending { it.sizeBytes }
        val cutoffMs = System.currentTimeMillis() - oldDaysThreshold * 24L * 60L * 60L * 1000L
        val old = files.filter { it.lastModifiedMs in 1..cutoffMs }.sortedBy { it.lastModifiedMs }
        val empty = folders.filter { f ->
            if (!f.isSafUri) (File(f.pathOrUri).list()?.isEmpty() == true)
            else f.childCount == 0
        }
        val noExt = files.filter { it.extension.isEmpty() }
        val suspicious = files.filter { it.isSuspicious || it.extension in setOf("sh", "bat", "exe", "vbs") }

        // Group strictly by matching size first, then verify SHA-256 content hash (never name-only!)
        val bySize = files.filter { it.sizeBytes > 0L }.groupBy { it.sizeBytes }.filterValues { it.size >= 2 }
        val dupGroups = mutableListOf<FmDuplicateGroup>()
        for ((size, group) in bySize) {
            if (isCancelled()) break
            if (size > 100L * 1024L * 1024L) continue // keep hash scan fast
            val byHash = mutableMapOf<String, MutableList<FmItem>>()
            for (f in group) {
                if (isCancelled()) break
                val hash = computeQuickSha256(context, f) ?: continue
                byHash.getOrPut(hash) { mutableListOf() }.add(f)
            }
            byHash.forEach { (hash, matched) ->
                if (matched.size >= 2) dupGroups.add(FmDuplicateGroup(hash, size, matched))
            }
        }

        return FmStorageAnalysis(
            scannedAtMs = System.currentTimeMillis(),
            totalScannedFiles = files.size,
            totalScannedFolders = folders.size,
            totalScannedBytes = files.sumOf { it.sizeBytes },
            breakdown = breakdown,
            largeFiles = large,
            duplicateGroups = dupGroups.sortedByDescending { it.reclaimableBytes },
            emptyFolders = empty,
            oldFiles = old,
            filesWithoutExtension = noExt,
            suspiciousFiles = suspicious
        )
    }

    private fun computeQuickSha256(context: Context, item: FmItem): String? = runCatching {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(32 * 1024)
        openInputStream(context, item).use { input ->
            while (true) {
                val r = input.read(buf)
                if (r <= 0) break
                md.update(buf, 0, r)
            }
        }
        md.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()

    // --- Batch Rename & Manual Organization Preview Helpers ---

    fun previewBatchRename(items: List<FmItem>, rule: FmBatchRenameRule): List<Pair<FmItem, String>> {
        val dateStamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        val used = mutableSetOf<String>()
        return items.mapIndexed { idx, item ->
            val origExt = if (!item.isDirectory && rule.preserveExtension) item.extension else ""
            val origStem = if (origExt.isNotEmpty()) item.name.substringBeforeLast('.') else item.name
            var stem = origStem
            if (rule.findText.isNotEmpty()) {
                stem = stem.replace(rule.findText, rule.replaceText, ignoreCase = false)
            }
            stem = when (rule.caseMode) {
                "LOWER" -> stem.lowercase(Locale.US)
                "UPPER" -> stem.uppercase(Locale.US)
                "TITLE" -> stem.split(' ', '_').joinToString(" ") { w ->
                    w.lowercase(Locale.US).replaceFirstChar { it.titlecase(Locale.US) }
                }
                else -> stem
            }
            val numStr = if (rule.addNumbering) {
                "_" + (rule.startNumber + idx).toString().padStart(rule.padDigits.coerceIn(1, 6), '0')
            } else ""
            val dateStr = if (rule.appendDate) "_$dateStamp" else ""
            val combinedStem = FileManagerFormatIntelligence.sanitizeFileName("${rule.prefix}$stem${rule.suffix}$dateStr$numStr")
            var finalName = if (origExt.isNotEmpty()) "$combinedStem.$origExt" else combinedStem
            var dupCounter = 1
            while (!used.add(finalName.lowercase(Locale.US))) {
                finalName = if (origExt.isNotEmpty()) "${combinedStem}_$dupCounter.$origExt" else "${combinedStem}_$dupCounter"
                dupCounter++
            }
            item to finalName
        }
    }

    fun previewOrganizationPlan(items: List<FmItem>, rules: List<FmOrgRule>): List<Pair<FmItem, String>> {
        val matches = mutableListOf<Pair<FmItem, String>>()
        items.filter { !it.isDirectory }.forEach { item ->
            val hit = rules.firstOrNull { rule ->
                val extOk = rule.matchExtension.isBlank() ||
                    item.extension.equals(rule.matchExtension.trim().trimStart('.'), ignoreCase = true)
                val nameOk = rule.matchNameContains.isBlank() ||
                    item.name.contains(rule.matchNameContains.trim(), ignoreCase = true)
                val catOk = rule.matchCategory == FmCategory.ALL || item.category == rule.matchCategory
                extOk && nameOk && catOk
            }
            if (hit != null) {
                matches.add(item to FileManagerFormatIntelligence.sanitizeFileName(hit.targetSubfolderName))
            }
        }
        return matches
    }
}
