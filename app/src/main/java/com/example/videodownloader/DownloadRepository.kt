package com.example.videodownloader

import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class DownloadStatus {
    PENDING,     // Waiting in queue (not processed)
    PROCESSING,  // Processed and ready to download
    QUEUED,      // Queued/Ready (compatibility alias)
    DOWNLOADING, // Actively downloading
    MERGING,     // Merging audio/video chunks
    PAUSED,      // Paused
    COMPLETED,   // Completed
    FAILED,      // Failed
    CANCELLED    // Cancelled
}

data class DownloadItem(
    val id: String,
    val url: String,
    val title: String,
    val formatId: String,
    val extension: String,
    val isAudioOnly: Boolean,
    val isCombined: Boolean,
    val fileSizeBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val durationSeconds: Long = 0L,
    val progress: Int = 0,
    val downloadSpeed: String = "Pending",
    val status: DownloadStatus = DownloadStatus.PENDING,
    val errorMessage: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val savedUri: String? = null,
    val savedPath: String? = null,
    val thumbnailUrl: String = "",
    val resolutionLabel: String = "",
    val chunkProgresses: List<Float> = emptyList(),
    val downloadSubtitles: Boolean = false,
    val hasSubtitles: Boolean = false
)

object DownloadRepository {
    private const val TAG = "DownloadRepository"
    private const val PREFS_NAME = "download_repository_prefs"
    private const val KEY_ITEMS_JSON = "items_json"
    private const val KEY_MAX_CONCURRENT = "max_concurrent_downloads"

    private const val MAX_CONCURRENT_DOWNLOADS = 5
    private const val MAX_CONCURRENT_PROCESSING = 5

    private val _downloadItems = MutableStateFlow<List<DownloadItem>>(emptyList())
    val downloadItems: StateFlow<List<DownloadItem>> = _downloadItems.asStateFlow()

    private val _maxConcurrentDownloads = MutableStateFlow(MAX_CONCURRENT_DOWNLOADS)
    val maxConcurrentDownloads: StateFlow<Int> = _maxConcurrentDownloads.asStateFlow()

    @Volatile
    private var initialized = false

    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncLock = Any()

    @Volatile
    private var lastSyncTimestamp = 0L

    private const val SYNC_COOLDOWN_MS = 10_000L

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val appContext = context.applicationContext
            val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            _maxConcurrentDownloads.value = prefs.getInt(KEY_MAX_CONCURRENT, MAX_CONCURRENT_DOWNLOADS).coerceIn(1, MAX_CONCURRENT_DOWNLOADS)
            val jsonString = prefs.getString(KEY_ITEMS_JSON, null)
            if (!jsonString.isNullOrEmpty()) {
                try {
                    val list = mutableListOf<DownloadItem>()
                    val array = JSONArray(jsonString)
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        val statusStr = obj.optString("status", DownloadStatus.FAILED.name)
                        var status = try {
                            DownloadStatus.valueOf(statusStr)
                        } catch (_: Exception) {
                            DownloadStatus.FAILED
                        }
                        // Mark active downloads/processing as PAUSED on app startup/restart
                        if (status == DownloadStatus.DOWNLOADING ||
                            status == DownloadStatus.MERGING ||
                            status == DownloadStatus.PROCESSING ||
                            status == DownloadStatus.QUEUED ||
                            status == DownloadStatus.PENDING
                        ) {
                            status = DownloadStatus.PAUSED
                        }
                        list.add(
                            DownloadItem(
                                id = obj.getString("id"),
                                url = obj.getString("url"),
                                title = obj.getString("title"),
                                formatId = obj.getString("formatId"),
                                extension = obj.getString("extension"),
                                isAudioOnly = obj.getBoolean("isAudioOnly"),
                                isCombined = obj.getBoolean("isCombined"),
                                fileSizeBytes = obj.optLong("fileSizeBytes", 0L),
                                downloadedBytes = obj.optLong("downloadedBytes", 0L),
                                durationSeconds = obj.optLong("durationSeconds", 0L),
                                progress = obj.optInt("progress", 0),
                                downloadSpeed = if (status == DownloadStatus.PAUSED) "Paused" else obj.optString("downloadSpeed", "Pending"),
                                status = status,
                                errorMessage = obj.optString("errorMessage", "").takeIf { it != "null" && !it.isNullOrBlank() },
                                timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                                savedUri = obj.optString("savedUri", "").takeIf { !it.isNullOrBlank() },
                                savedPath = obj.optString("savedPath", "").takeIf { !it.isNullOrBlank() },
                                thumbnailUrl = obj.optString("thumbnailUrl", ""),
                                resolutionLabel = obj.optString("resolutionLabel", ""),
                                downloadSubtitles = obj.optBoolean("downloadSubtitles", false),
                                hasSubtitles = obj.optBoolean("hasSubtitles", false)
                            )
                        )
                    }
                    _downloadItems.value = list.sortedByDescending { it.timestamp }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to load saved downloads", e)
                }
            }
            initialized = true
            repoScope.launch {
                syncWithStorageFolderAsync(appContext, force = true)
                _downloadItems.value
                    .asSequence()
                    .filter { it.status == DownloadStatus.COMPLETED && !it.extension.equals("apk", ignoreCase = true) }
                    .take(8)
                    .forEach { item ->
                        val targetPath = item.savedPath ?: item.savedUri ?: item.url.removePrefix("file://")
                        if (targetPath.isNotBlank()) {
                            LocalThumbnailHelper.getLocalThumbnail(appContext, targetPath, item.isAudioOnly)
                        }
                    }
            }
        }
    }

    private fun persist(context: Context) {
        try {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val array = JSONArray()
            _downloadItems.value.forEach { item ->
                val obj = JSONObject().apply {
                    put("id", item.id)
                    put("url", item.url)
                    put("title", item.title)
                    put("formatId", item.formatId)
                    put("extension", item.extension)
                    put("isAudioOnly", item.isAudioOnly)
                    put("isCombined", item.isCombined)
                    put("fileSizeBytes", item.fileSizeBytes)
                    put("downloadedBytes", item.downloadedBytes)
                    put("durationSeconds", item.durationSeconds)
                    put("progress", item.progress)
                    put("downloadSpeed", item.downloadSpeed)
                    put("status", item.status.name)
                    put("errorMessage", item.errorMessage ?: "")
                    put("timestamp", item.timestamp)
                    put("savedUri", item.savedUri ?: "")
                    put("savedPath", item.savedPath ?: "")
                    put("thumbnailUrl", item.thumbnailUrl)
                    put("resolutionLabel", item.resolutionLabel)
                    put("downloadSubtitles", item.downloadSubtitles)
                    put("hasSubtitles", item.hasSubtitles)
                }
                array.put(obj)
            }
            prefs.edit().putString(KEY_ITEMS_JSON, array.toString()).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to persist downloads", e)
        }
    }

    @Synchronized
    fun processQueue(context: Context) {
        init(context)

        val currentList = _downloadItems.value.toMutableList()
        var modified = false

        val activeLimit = _maxConcurrentDownloads.value.coerceIn(1, MAX_CONCURRENT_DOWNLOADS)

        var downloadingCount = currentList.count {
            it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.MERGING
        }
        var processingCount = currentList.count {
            it.status == DownloadStatus.PROCESSING || it.status == DownloadStatus.QUEUED
        }

        var availableDownloadSlots = (activeLimit - downloadingCount).coerceAtLeast(0)

        // 1. Promote items from PROCESSING/QUEUED to DOWNLOADING first
        if (availableDownloadSlots > 0) {
            for (i in currentList.indices) {
                if (availableDownloadSlots <= 0) break
                val item = currentList[i]
                if (item.status == DownloadStatus.PROCESSING || item.status == DownloadStatus.QUEUED) {
                    val updatedItem = item.copy(
                        status = DownloadStatus.DOWNLOADING,
                        downloadSpeed = "Connecting..."
                    )
                    currentList[i] = updatedItem
                    enqueueWork(context, updatedItem)
                    availableDownloadSlots--
                    modified = true
                }
            }
        }

        // Recalculate downloading count and slots
        downloadingCount = currentList.count {
            it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.MERGING
        }
        availableDownloadSlots = (activeLimit - downloadingCount).coerceAtLeast(0)

        // 2. If download slots are still open and no PROCESSING items left, promote PENDING directly to DOWNLOADING
        if (availableDownloadSlots > 0) {
            for (i in currentList.indices) {
                if (availableDownloadSlots <= 0) break
                val item = currentList[i]
                if (item.status == DownloadStatus.PENDING) {
                    val updatedItem = item.copy(
                        status = DownloadStatus.DOWNLOADING,
                        downloadSpeed = "Connecting..."
                    )
                    currentList[i] = updatedItem
                    enqueueWork(context, updatedItem)
                    availableDownloadSlots--
                    modified = true
                }
            }
        }

        // 3. Fill remaining PROCESSING slots (up to 5) from PENDING items
        processingCount = currentList.count {
            it.status == DownloadStatus.PROCESSING || it.status == DownloadStatus.QUEUED
        }
        var availableProcessingSlots = (MAX_CONCURRENT_PROCESSING - processingCount).coerceAtLeast(0)

        if (availableProcessingSlots > 0) {
            for (i in currentList.indices) {
                if (availableProcessingSlots <= 0) break
                val item = currentList[i]
                if (item.status == DownloadStatus.PENDING) {
                    val updatedItem = item.copy(
                        status = DownloadStatus.PROCESSING,
                        downloadSpeed = "Ready"
                    )
                    currentList[i] = updatedItem
                    availableProcessingSlots--
                    modified = true
                }
            }
        }

        if (modified) {
            _downloadItems.value = currentList
            persist(context)
            NotificationHelper.updateNotification(context)
        }
    }

    fun cleanMediaUrl(rawUrl: String): String {
        var clean = rawUrl.substringBefore("&si=").substringBefore("?si=").trim()
        if (clean.contains("youtu.be/")) {
            val videoId = clean.substringAfter("youtu.be/").substringBefore("?").substringBefore("&")
            if (videoId.isNotBlank()) return "https://www.youtube.com/watch?v=$videoId"
        }
        if (clean.contains("youtube.com/watch")) {
            val videoId = clean.substringAfter("v=").substringBefore("&").substringBefore("?")
            if (videoId.isNotBlank()) return "https://www.youtube.com/watch?v=$videoId"
        }
        if (clean.contains("youtube.com/shorts/")) {
            val videoId = clean.substringAfter("shorts/").substringBefore("?").substringBefore("&")
            if (videoId.isNotBlank()) return "https://www.youtube.com/watch?v=$videoId"
        }
        return clean
    }

    fun findDuplicateDownload(url: String, format: MediaFormat): DownloadItem? {
        val cleanUrl = cleanMediaUrl(url)
        return _downloadItems.value.firstOrNull { item ->
            item.status != DownloadStatus.CANCELLED &&
                    item.status != DownloadStatus.FAILED &&
                    cleanMediaUrl(item.url).equals(cleanUrl, ignoreCase = true) &&
                    isSameQualityOrFormat(item, format)
        }
    }

    private fun isSameQualityOrFormat(item: DownloadItem, format: MediaFormat): Boolean {
        if (item.formatId.isNotBlank() && format.formatId.isNotBlank() &&
            item.formatId.equals(format.formatId, ignoreCase = true)) return true

        val itemRes = item.resolutionLabel.lowercase().replace("p", "").trim()
        val fmtRes = deriveResolutionLabel(format).lowercase().replace("p", "").trim()

        if (itemRes.isNotBlank() && fmtRes.isNotBlank() && itemRes == fmtRes &&
            item.isAudioOnly == !format.hasVideo) return true

        if (item.isAudioOnly && !format.hasVideo &&
            item.extension.equals(format.extension, ignoreCase = true)) return true

        return false
    }

    fun checkAndWarnDuplicate(context: Context, url: String, format: MediaFormat): Boolean {
        init(context)
        val duplicate = findDuplicateDownload(url, format)
        if (duplicate != null) {
            val qualityLabel = format.resolution.ifBlank {
                duplicate.resolutionLabel.ifBlank { format.extension.uppercase() }
            }
            Toast.makeText(
                context.applicationContext,
                "Already downloaded in $qualityLabel quality. Please select a different quality.",
                Toast.LENGTH_LONG
            ).show()
            return true
        }
        return false
    }

    private fun getDedupeKey(title: String, extension: String, path: String?): String {
        val cleanTitle = sanitizeFileName(title).lowercase().trim()
        val cleanExt = extension.lowercase().trim()
        if (!path.isNullOrBlank()) {
            val fileName = java.io.File(path).name.lowercase().trim()
            if (fileName.isNotBlank()) return fileName
        }
        return "$cleanTitle.$cleanExt"
    }

    suspend fun syncWithStorageFolderAsync(context: Context, force: Boolean = false): Int {
        val now = System.currentTimeMillis()
        if (!force && (now - lastSyncTimestamp) < SYNC_COOLDOWN_MS) {
            return 0
        }
        return withContext(Dispatchers.IO) {
            syncWithStorageFolder(context, force)
        }
    }

    fun syncWithStorageFolder(context: Context, force: Boolean = true): Int = synchronized(syncLock) {
        val now = System.currentTimeMillis()
        if (!force && (now - lastSyncTimestamp) < SYNC_COOLDOWN_MS) {
            return@synchronized 0
        }
        var newlyRestoredCount = 0
        try {
            val currentList = _downloadItems.value.toMutableList()
            var listUpdated = false

            val validExtensions = listOf(
                "mp4", "webm", "mkv", "mp3", "m4a", "opus", "3gp",
                "avi", "mov", "flv", "apk", "ts", "m4v", "aac", "flac", "wav", "ogg",
                "jpg", "jpeg", "png", "webp", "gif", "bmp"
            )

            // Direct File System Traversal ONLY inside VideoDownloader target folders
            val targetDirs = listOf(
                java.io.File("/storage/emulated/0/Download/VideoDownloader"),
                java.io.File("/storage/emulated/0/Downloads/VideoDownloader"),
                java.io.File("/storage/emulated/0/Download/Video Downloader"),
                java.io.File("/sdcard/Download/VideoDownloader"),
                java.io.File("/sdcard/Downloads/VideoDownloader"),
                java.io.File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), "VideoDownloader"),
                java.io.File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), "Video Downloader"),
                java.io.File(android.os.Environment.getExternalStorageDirectory(), "Download/VideoDownloader"),
                java.io.File(android.os.Environment.getExternalStorageDirectory(), "Download/Video Downloader"),
                java.io.File(android.os.Environment.getExternalStorageDirectory(), "VideoDownloader"),
                context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS),
                java.io.File(context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS), "VideoDownloader"),
                context.getExternalFilesDir(null)
            )

            fun isVideoDownloaderPath(pathOrUrl: String?): Boolean {
                if (pathOrUrl.isNullOrBlank()) return false
                val lower = pathOrUrl.lowercase()
                return lower.contains("videodownloader") || lower.contains("video downloader")
            }

            val itemsToRemove = mutableSetOf<String>()

            // STEP 1: Purge any non-VideoDownloader local files & verify existing items
            for (i in currentList.indices) {
                val item = currentList[i]

                val isLocalFile = item.url.startsWith("file://") || item.url.startsWith("content://")
                if (isLocalFile && !isVideoDownloaderPath(item.savedPath) && !isVideoDownloaderPath(item.url)) {
                    itemsToRemove.add(item.id)
                    listUpdated = true
                    continue
                }

                var verifiedFile: java.io.File? = null

                if (!item.savedPath.isNullOrBlank()) {
                    val f = java.io.File(item.savedPath)
                    if (f.exists() && f.isFile && f.length() > 0 && isVideoDownloaderPath(f.absolutePath)) {
                        verifiedFile = f
                    }
                }

                if (verifiedFile == null) {
                    val safeTitle = sanitizeFileName(item.title)
                    for (dir in targetDirs) {
                        if (dir == null || !dir.exists() || !dir.isDirectory) continue
                        val exact = java.io.File(dir, "$safeTitle.${item.extension}")
                        if (exact.exists() && exact.isFile && exact.length() > 0) {
                            verifiedFile = exact
                            break
                        }
                        val rawExact = java.io.File(dir, "${item.title}.${item.extension}")
                        if (rawExact.exists() && rawExact.isFile && rawExact.length() > 0) {
                            verifiedFile = rawExact
                            break
                        }
                    }
                }

                if (verifiedFile != null) {
                    val needsStatusUpdate = item.status != DownloadStatus.COMPLETED
                    val needsPathUpdate = item.savedPath != verifiedFile.absolutePath
                    val needsSizeUpdate = item.fileSizeBytes <= 0L

                    if (needsStatusUpdate || needsPathUpdate || needsSizeUpdate) {
                        currentList[i] = item.copy(
                            status = DownloadStatus.COMPLETED,
                            savedPath = verifiedFile.absolutePath,
                            fileSizeBytes = verifiedFile.length(),
                            downloadedBytes = verifiedFile.length(),
                            progress = 100,
                            downloadSpeed = "Done",
                            thumbnailUrl = if (item.thumbnailUrl.isNotBlank()) item.thumbnailUrl else if (item.url.startsWith("http")) deriveYouTubeThumbnail(item.url) else ""
                        )
                        listUpdated = true
                        newlyRestoredCount++
                    }
                } else if (item.status == DownloadStatus.COMPLETED) {
                    itemsToRemove.add(item.id)
                    listUpdated = true
                }
            }

            if (itemsToRemove.isNotEmpty()) {
                currentList.removeAll { it.id in itemsToRemove }
            }

            val knownPaths = currentList.mapNotNull { it.savedPath?.lowercase() }.toMutableSet()
            val knownDedupeKeys = currentList.map { getDedupeKey(it.title, it.extension, it.savedPath) }.toMutableSet()

            // STEP 2: Scan target VideoDownloader directories
            for (dir in targetDirs) {
                if (dir == null || !dir.exists() || !dir.isDirectory) continue
                val files = dir.listFiles() ?: continue

                for (file in files) {
                    if (file.isFile && file.length() > 0 && !file.name.startsWith(".")) {
                        val ext = file.extension.lowercase()
                        if (ext in validExtensions) {
                            val pathLower = file.absolutePath.lowercase()
                            val nameWithoutExt = file.nameWithoutExtension
                            val dedupeKey = getDedupeKey(nameWithoutExt, ext, file.absolutePath)

                            if (pathLower !in knownPaths && dedupeKey !in knownDedupeKeys) {
                                val isAudio = ext in listOf("mp3", "m4a", "opus", "aac", "flac", "wav", "ogg")
                                val item = DownloadItem(
                                    id = UUID.randomUUID().toString(),
                                    url = "file://" + file.absolutePath,
                                    title = nameWithoutExt,
                                    formatId = ext,
                                    extension = ext,
                                    isAudioOnly = isAudio,
                                    isCombined = true,
                                    fileSizeBytes = file.length(),
                                    downloadedBytes = file.length(),
                                    progress = 100,
                                    downloadSpeed = "Done",
                                    status = DownloadStatus.COMPLETED,
                                    timestamp = file.lastModified(),
                                    savedPath = file.absolutePath
                                )
                                currentList.add(0, item)
                                knownPaths.add(pathLower)
                                knownDedupeKeys.add(dedupeKey)
                                listUpdated = true
                                newlyRestoredCount++
                            }
                        }
                    }
                }
            }

            // STEP 3: MediaStore ContentResolver Query restricted strictly to VideoDownloader folder
            val collections = mutableListOf<android.net.Uri>()
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                collections.add(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI)
                collections.add(android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
                collections.add(android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI)
            } else {
                collections.add(android.provider.MediaStore.Files.getContentUri("external"))
            }

            val projection = mutableListOf(
                android.provider.MediaStore.MediaColumns._ID,
                android.provider.MediaStore.MediaColumns.DISPLAY_NAME,
                android.provider.MediaStore.MediaColumns.DATA,
                android.provider.MediaStore.MediaColumns.SIZE,
                android.provider.MediaStore.MediaColumns.DATE_MODIFIED
            )
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                projection.add(android.provider.MediaStore.MediaColumns.RELATIVE_PATH)
            }

            for (collection in collections) {
                try {
                    context.contentResolver.query(collection, projection.toTypedArray(), null, null, null)?.use { cursor ->
                        val idCol = cursor.getColumnIndex(android.provider.MediaStore.MediaColumns._ID)
                        val nameCol = cursor.getColumnIndex(android.provider.MediaStore.MediaColumns.DISPLAY_NAME)
                        val dataCol = cursor.getColumnIndex(android.provider.MediaStore.MediaColumns.DATA)
                        val sizeCol = cursor.getColumnIndex(android.provider.MediaStore.MediaColumns.SIZE)
                        val dateCol = cursor.getColumnIndex(android.provider.MediaStore.MediaColumns.DATE_MODIFIED)
                        val relCol = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                            cursor.getColumnIndex(android.provider.MediaStore.MediaColumns.RELATIVE_PATH)
                        } else -1

                        while (cursor.moveToNext()) {
                            val mediaId = if (idCol >= 0) cursor.getLong(idCol) else 0L
                            val name = if (nameCol >= 0) cursor.getString(nameCol) else null
                            val path = if (dataCol >= 0) cursor.getString(dataCol) else null
                            val relPath = if (relCol >= 0) cursor.getString(relCol) else null
                            val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                            val dateSec = if (dateCol >= 0) cursor.getLong(dateCol) else 0L

                            if (!name.isNullOrBlank()) {
                                val ext = name.substringAfterLast(".", "").lowercase()
                                val title = name.substringBeforeLast(".")
                                val pathLower = path?.lowercase()
                                val relPathLower = relPath?.lowercase()

                                val isVideoDownloaderFolder = (pathLower != null && (
                                        pathLower.contains("videodownloader") ||
                                                pathLower.contains("video downloader")
                                        )) || (relPathLower != null && (
                                        relPathLower.contains("videodownloader") ||
                                                relPathLower.contains("video downloader")
                                        ))

                                if (isVideoDownloaderFolder && ext in validExtensions) {
                                    val contentUri = android.content.ContentUris.withAppendedId(collection, mediaId).toString()
                                    val pathKey = pathLower ?: contentUri.lowercase()
                                    val dedupeKey = getDedupeKey(title, ext, path ?: name)

                                    if (pathKey !in knownPaths && dedupeKey !in knownDedupeKeys) {
                                        val isAudio = ext in listOf("mp3", "m4a", "opus", "aac", "flac", "wav", "ogg")
                                        val resolvedPath = path ?: if (!relPath.isNullOrBlank()) "/storage/emulated/0/$relPath$name" else "/storage/emulated/0/Download/VideoDownloader/$name"
                                        val item = DownloadItem(
                                            id = UUID.randomUUID().toString(),
                                            url = contentUri,
                                            title = title,
                                            formatId = ext,
                                            extension = ext,
                                            isAudioOnly = isAudio,
                                            isCombined = true,
                                            fileSizeBytes = if (size > 0) size else 1024L,
                                            downloadedBytes = if (size > 0) size else 1024L,
                                            progress = 100,
                                            downloadSpeed = "Done",
                                            status = DownloadStatus.COMPLETED,
                                            timestamp = if (dateSec > 0) dateSec * 1000 else System.currentTimeMillis(),
                                            savedUri = contentUri,
                                            savedPath = resolvedPath
                                        )
                                        currentList.add(0, item)
                                        knownPaths.add(pathKey)
                                        knownDedupeKeys.add(dedupeKey)
                                        listUpdated = true
                                        newlyRestoredCount++
                                    }
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "MediaStore collection query failed: $collection", e)
                }
            }

            val finalUniqueList = currentList
                .distinctBy { getDedupeKey(it.title, it.extension, it.savedPath) }
                .sortedByDescending { it.timestamp }

            if (listUpdated || finalUniqueList.size != _downloadItems.value.size) {
                val latestMap = _downloadItems.value.associateBy { it.id }
                val mergedList = finalUniqueList.map { synced ->
                    val latest = latestMap[synced.id]
                    if (latest != null && latest.status != DownloadStatus.COMPLETED && synced.status != DownloadStatus.COMPLETED) {
                        latest
                    } else {
                        synced
                    }
                }.toMutableList()
                val mergedIds = mergedList.map { it.id }.toSet()
                _downloadItems.value.forEach { latest ->
                    if (latest.id !in mergedIds && latest.status != DownloadStatus.COMPLETED) {
                        mergedList.add(0, latest)
                    }
                }
                _downloadItems.value = mergedList.sortedByDescending { it.timestamp }
                persist(context)
                Log.d(TAG, "Successfully synced storage: $newlyRestoredCount items restored/verified, total: ${mergedList.size}")
            }
            lastSyncTimestamp = System.currentTimeMillis()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to sync with storage folder", e)
        }
        return@synchronized newlyRestoredCount
    }

    fun startDownload(
        context: Context,
        url: String,
        title: String,
        format: MediaFormat,
        durationSeconds: Long = 0L,
        thumbnailUrl: String = "",
        downloadSubtitles: Boolean = false
    ): String {
        init(context)
        val downloadId = UUID.randomUUID().toString()
        val derived = deriveUniqueTitle(url, title, downloadId)
        val resLabel = deriveResolutionLabel(format)
        val initialTitle = ensureUniqueTitle(
            baseTitle = derived,
            resolutionOrFormat = resLabel,
            existingItems = _downloadItems.value,
            currentItemId = downloadId
        )

        val item = DownloadItem(
            id = downloadId,
            url = url,
            title = initialTitle,
            formatId = format.formatId,
            extension = format.extension,
            isAudioOnly = !format.hasVideo,
            isCombined = format.isCombined,
            fileSizeBytes = format.fileSizeBytes,
            durationSeconds = durationSeconds,
            status = DownloadStatus.PENDING,
            downloadSpeed = "Pending",
            thumbnailUrl = thumbnailUrl.ifBlank { deriveYouTubeThumbnail(url) },
            resolutionLabel = resLabel,
            downloadSubtitles = downloadSubtitles
        )

        _downloadItems.value = listOf(item) + _downloadItems.value
        persist(context)

        if (url.isNotBlank() && url.startsWith("http")) {
            TelemetryHelper.logSearchQuery(context, url, initialTitle)
        }

        processQueue(context)
        NotificationHelper.updateNotification(context)
        return downloadId
    }

    fun startBatchDownloads(
        context: Context,
        items: List<PlaylistItem>,
        format: MediaFormat,
        downloadSubtitles: Boolean = false,
        playlistUrl: String? = null
    ) {
        init(context)
        if (items.isEmpty()) return

        val newDownloadItems = mutableListOf<DownloadItem>()

        items.forEach { item ->
            val downloadId = UUID.randomUUID().toString()
            val derived = deriveUniqueTitle(item.url, item.title, downloadId)
            val resLabel = deriveResolutionLabel(format)
            val initialTitle = ensureUniqueTitle(
                baseTitle = derived,
                resolutionOrFormat = resLabel,
                existingItems = _downloadItems.value + newDownloadItems,
                currentItemId = downloadId
            )

            if (item.url.isNotBlank() && item.url.startsWith("http")) {
                TelemetryHelper.logSearchQuery(context, item.url, initialTitle, playlistUrl = playlistUrl)
            }

            val downloadItem = DownloadItem(
                id = downloadId,
                url = item.url,
                title = initialTitle,
                formatId = format.formatId,
                extension = format.extension,
                isAudioOnly = !format.hasVideo,
                isCombined = format.isCombined,
                fileSizeBytes = format.fileSizeBytes,
                durationSeconds = item.durationSeconds,
                status = DownloadStatus.PENDING,
                downloadSpeed = "Pending",
                thumbnailUrl = item.thumbnailUrl.ifBlank { deriveYouTubeThumbnail(item.url) },
                resolutionLabel = deriveResolutionLabel(format),
                downloadSubtitles = downloadSubtitles
            )
            newDownloadItems.add(downloadItem)
        }

        _downloadItems.value = newDownloadItems + _downloadItems.value
        persist(context)

        processQueue(context)
        NotificationHelper.updateNotification(context)
    }

    private fun enqueueWork(context: Context, item: DownloadItem) {
        val workData = workDataOf(
            DownloadWorker.KEY_DOWNLOAD_ID to item.id,
            DownloadWorker.KEY_URL to item.url,
            DownloadWorker.KEY_FORMAT_ID to item.formatId,
            DownloadWorker.KEY_EXTENSION to item.extension,
            DownloadWorker.KEY_TITLE to item.title,
            DownloadWorker.KEY_IS_AUDIO_ONLY to item.isAudioOnly,
            DownloadWorker.KEY_IS_COMBINED to item.isCombined,
            DownloadWorker.KEY_FILE_SIZE to item.fileSizeBytes,
            DownloadWorker.KEY_DURATION to item.durationSeconds
        )

        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(workData)
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .addTag(item.id)
            .addTag(SharePopupActivity.WORK_NAME)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueue(request)
    }

    fun updateProgress(
        context: Context,
        id: String,
        progress: Int,
        speed: String,
        status: DownloadStatus = DownloadStatus.DOWNLOADING,
        title: String? = null,
        downloadedBytes: Long = 0L,
        fileSizeBytes: Long = 0L,
        chunkProgresses: List<Float> = emptyList()
    ) {
        var statusChanged = false
        var isTerminalOrPaused = false

        _downloadItems.value = _downloadItems.value.map { item ->
            if (item.id == id) {
                if (item.status != status) {
                    statusChanged = true
                    if (status == DownloadStatus.FAILED || status == DownloadStatus.CANCELLED || status == DownloadStatus.PAUSED) {
                        isTerminalOrPaused = true
                    }
                }
                val newTotalSize = if (fileSizeBytes > 0L) fileSizeBytes else item.fileSizeBytes
                val newDownloadedBytes = when {
                    downloadedBytes > 0L -> downloadedBytes
                    newTotalSize > 0L -> (newTotalSize * progress / 100)
                    else -> item.downloadedBytes
                }
                item.copy(
                    title = if (!title.isNullOrBlank()) title else item.title,
                    fileSizeBytes = newTotalSize,
                    downloadedBytes = newDownloadedBytes,
                    progress = progress,
                    downloadSpeed = speed,
                    status = status,
                    chunkProgresses = if (chunkProgresses.isNotEmpty()) chunkProgresses else item.chunkProgresses
                )
            } else {
                item
            }
        }

        if (statusChanged || progress == 100) {
            persist(context)
        }
        NotificationHelper.updateNotification(context)
        if (isTerminalOrPaused) {
            processQueue(context)
        }
    }

    fun markCompleted(
        context: Context,
        id: String,
        actualSizeBytes: Long = 0L,
        savedUri: String? = null,
        savedPath: String? = null,
        actualTitle: String? = null,
        actualDurationSeconds: Long = 0L,
        hasSubtitles: Boolean = false
    ) {
        _downloadItems.value = _downloadItems.value.map { item ->
            if (item.id == id) {
                val finalSize = if (actualSizeBytes > 0) actualSizeBytes else item.fileSizeBytes
                val finalDuration = if (actualDurationSeconds > 0L) actualDurationSeconds else item.durationSeconds
                item.copy(
                    title = if (!actualTitle.isNullOrBlank()) actualTitle else item.title,
                    progress = 100,
                    downloadSpeed = "Done",
                    status = DownloadStatus.COMPLETED,
                    fileSizeBytes = finalSize,
                    downloadedBytes = finalSize,
                    durationSeconds = finalDuration,
                    hasSubtitles = hasSubtitles || item.downloadSubtitles,
                    savedUri = savedUri ?: item.savedUri,
                    savedPath = savedPath ?: item.savedPath
                )
            } else {
                item
            }
        }
        persist(context)
        NotificationHelper.updateNotification(context)
        processQueue(context)
    }

    fun markFailed(context: Context, id: String, error: String) {
        _downloadItems.value = _downloadItems.value.map { item ->
            if (item.id == id) {
                item.copy(
                    status = DownloadStatus.FAILED,
                    errorMessage = error,
                    downloadSpeed = "Failed"
                )
            } else {
                item
            }
        }
        persist(context)
        NotificationHelper.updateNotification(context)
        processQueue(context)
    }

    fun pauseDownload(context: Context, id: String) {
        try {
            YoutubeDL.getInstance().destroyProcessById(id)
        } catch (e: Exception) {
            Log.w(TAG, "Error destroying process $id", e)
        }
        try {
            WorkManager.getInstance(context.applicationContext).cancelAllWorkByTag(id)
        } catch (e: Exception) {
            Log.e(TAG, "Error cancelling work $id", e)
        }
        _downloadItems.value = _downloadItems.value.map { item ->
            if (item.id == id) {
                item.copy(
                    status = DownloadStatus.PAUSED,
                    downloadSpeed = "Paused"
                )
            } else {
                item
            }
        }
        persist(context)
        NotificationHelper.updateNotification(context)
        processQueue(context)
    }

    fun resumeDownload(context: Context, id: String) {
        _downloadItems.value = _downloadItems.value.map { item ->
            if (item.id == id) {
                item.copy(
                    status = DownloadStatus.PENDING,
                    downloadSpeed = "Pending",
                    errorMessage = null
                )
            } else {
                item
            }
        }
        persist(context)
        NotificationHelper.updateNotification(context)
        processQueue(context)
    }

    fun pauseAll(context: Context) {
        val activeIds = _downloadItems.value.filter {
            it.status == DownloadStatus.DOWNLOADING ||
                    it.status == DownloadStatus.MERGING ||
                    it.status == DownloadStatus.PROCESSING ||
                    it.status == DownloadStatus.QUEUED ||
                    it.status == DownloadStatus.PENDING
        }.map { it.id }

        activeIds.forEach { id ->
            try {
                YoutubeDL.getInstance().destroyProcessById(id)
            } catch (_: Exception) {}
            try {
                WorkManager.getInstance(context.applicationContext).cancelAllWorkByTag(id)
            } catch (_: Exception) {}
        }

        _downloadItems.value = _downloadItems.value.map { item ->
            if (activeIds.contains(item.id)) {
                item.copy(
                    status = DownloadStatus.PAUSED,
                    downloadSpeed = "Paused"
                )
            } else {
                item
            }
        }
        persist(context)
        NotificationHelper.updateNotification(context)
        processQueue(context)
    }

    fun resumeAll(context: Context) {
        _downloadItems.value = _downloadItems.value.map { item ->
            if (item.status == DownloadStatus.PAUSED ||
                item.status == DownloadStatus.FAILED ||
                item.status == DownloadStatus.CANCELLED
            ) {
                item.copy(
                    status = DownloadStatus.PENDING,
                    downloadSpeed = "Pending",
                    errorMessage = null
                )
            } else {
                item
            }
        }
        persist(context)
        NotificationHelper.updateNotification(context)
        processQueue(context)
    }

    fun cancelAll(context: Context) {
        val cancellableIds = _downloadItems.value.filter {
            it.status == DownloadStatus.DOWNLOADING ||
                    it.status == DownloadStatus.MERGING ||
                    it.status == DownloadStatus.PROCESSING ||
                    it.status == DownloadStatus.QUEUED ||
                    it.status == DownloadStatus.PENDING ||
                    it.status == DownloadStatus.PAUSED
        }.map { it.id }

        cancellableIds.forEach { id ->
            try {
                YoutubeDL.getInstance().destroyProcessById(id)
            } catch (_: Exception) {}
            try {
                WorkManager.getInstance(context.applicationContext).cancelAllWorkByTag(id)
            } catch (_: Exception) {}
        }

        _downloadItems.value = _downloadItems.value.map { item ->
            if (cancellableIds.contains(item.id)) {
                item.copy(
                    status = DownloadStatus.CANCELLED,
                    downloadSpeed = "Cancelled"
                )
            } else {
                item
            }
        }
        persist(context)
        NotificationHelper.updateNotification(context)
        processQueue(context)
    }

    fun cancelDownload(context: Context, id: String) {
        try {
            YoutubeDL.getInstance().destroyProcessById(id)
        } catch (e: Exception) {
            Log.w(TAG, "Error destroying process $id", e)
        }
        try {
            WorkManager.getInstance(context.applicationContext).cancelAllWorkByTag(id)
        } catch (e: Exception) {
            Log.e(TAG, "Error cancelling work $id", e)
        }
        _downloadItems.value = _downloadItems.value.map { item ->
            if (item.id == id) {
                item.copy(
                    status = DownloadStatus.CANCELLED,
                    downloadSpeed = "Cancelled"
                )
            } else {
                item
            }
        }
        persist(context)
        NotificationHelper.updateNotification(context)
        processQueue(context)
    }

    fun retryDownload(context: Context, id: String) {
        val target = _downloadItems.value.find { it.id == id } ?: return
        val updated = target.copy(
            status = DownloadStatus.PENDING,
            downloadSpeed = "Pending",
            errorMessage = null,
            timestamp = System.currentTimeMillis()
        )
        _downloadItems.value = _downloadItems.value.map { if (it.id == id) updated else it }
            .sortedByDescending { it.timestamp }
        persist(context)
        NotificationHelper.updateNotification(context)
        processQueue(context)
    }

    fun removeItem(context: Context, id: String) {
        try {
            YoutubeDL.getInstance().destroyProcessById(id)
        } catch (_: Exception) {}
        try {
            WorkManager.getInstance(context.applicationContext).cancelAllWorkByTag(id)
        } catch (_: Exception) {}
        _downloadItems.value = _downloadItems.value.filterNot { it.id == id }
        persist(context)
        NotificationHelper.updateNotification(context)
        processQueue(context)
    }

    fun deletePermanently(context: Context, id: String) {
        val item = _downloadItems.value.firstOrNull { it.id == id }
        if (item != null) {
            try {
                if (!item.savedPath.isNullOrBlank()) {
                    val file = java.io.File(item.savedPath)
                    if (file.exists()) {
                        file.delete()
                    }
                }
                if (!item.savedUri.isNullOrBlank()) {
                    try {
                        val uri = android.net.Uri.parse(item.savedUri)
                        context.contentResolver.delete(uri, null, null)
                    } catch (_: Exception) {}
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to erase file permanently for id $id", e)
            }
        }
        removeItem(context, id)
    }

    fun clearCancelledAndFailed(context: Context) {
        _downloadItems.value = _downloadItems.value.filterNot {
            it.status == DownloadStatus.CANCELLED || it.status == DownloadStatus.FAILED
        }
        persist(context)
        NotificationHelper.updateNotification(context)
        processQueue(context)
    }

    fun clearCompleted(context: Context) {
        _downloadItems.value = _downloadItems.value.filterNot {
            it.status == DownloadStatus.COMPLETED
        }
        persist(context)
        NotificationHelper.updateNotification(context)
        processQueue(context)
    }

    fun renameItem(context: Context, id: String, newTitle: String) {
        _downloadItems.value = _downloadItems.value.map { item ->
            if (item.id == id) {
                item.copy(title = newTitle)
            } else {
                item
            }
        }
        persist(context)
        Toast.makeText(context, "Renamed to '$newTitle'", Toast.LENGTH_SHORT).show()
    }

    fun convertToMusic(context: Context, item: DownloadItem) {
        Toast.makeText(context, "Converting '${item.title}' to MP3...", Toast.LENGTH_SHORT).show()
        val audioFormat = MediaFormat(
            formatId = "bestaudio[ext=m4a]/bestaudio/140",
            extension = "mp3",
            fileSizeBytes = 0L,
            resolution = "Audio (MP3)",
            formatNote = "Converted MP3 Audio",
            bitrate = 128.0,
            hasVideo = false,
            hasAudio = true,
            isCombined = false
        )
        startDownload(
            context = context,
            url = item.url,
            title = "${item.title} (Audio)",
            format = audioFormat,
            durationSeconds = item.durationSeconds,
            thumbnailUrl = item.thumbnailUrl
        )
    }

    // ── Queue Control Enhancements (Used by QueueScreen) ───────────

    fun setMaxConcurrentDownloads(context: Context, limit: Int) {
        val clamped = limit.coerceIn(1, MAX_CONCURRENT_DOWNLOADS)
        _maxConcurrentDownloads.value = clamped
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_MAX_CONCURRENT, clamped)
            .apply()
        processQueue(context)
    }

    fun prioritizeDownload(context: Context, id: String) {
        val list = _downloadItems.value.toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        if (idx <= 0) return
        val target = list.removeAt(idx)
        val bumped = target.copy(
            status = if (target.status == DownloadStatus.PAUSED || target.status == DownloadStatus.FAILED) {
                DownloadStatus.PENDING
            } else {
                target.status
            },
            timestamp = System.currentTimeMillis()
        )
        list.add(0, bumped)
        _downloadItems.value = list
        persist(context)
        processQueue(context)
        Toast.makeText(context.applicationContext, "Moved to top of queue", Toast.LENGTH_SHORT).show()
    }

    fun retryAllFailed(context: Context) {
        val hasFailed = _downloadItems.value.any { it.status == DownloadStatus.FAILED }
        if (!hasFailed) return
        _downloadItems.value = _downloadItems.value.map { item ->
            if (item.status == DownloadStatus.FAILED) {
                item.copy(
                    status = DownloadStatus.PENDING,
                    downloadSpeed = "Pending",
                    errorMessage = null,
                    timestamp = System.currentTimeMillis()
                )
            } else {
                item
            }
        }.sortedByDescending { it.timestamp }
        persist(context)
        NotificationHelper.updateNotification(context)
        processQueue(context)
    }

    fun addCompletedLocalFile(context: Context, file: java.io.File, isVideo: Boolean) {
        init(context)
        val ext = file.extension.lowercase().ifEmpty { if (isVideo) "mp4" else "jpg" }
        val title = sanitizeFileName(file.nameWithoutExtension)
        val pathLower = file.absolutePath.lowercase()

        val existing = _downloadItems.value.firstOrNull {
            it.savedPath?.lowercase() == pathLower ||
                    (it.title.equals(title, ignoreCase = true) && it.extension.equals(ext, ignoreCase = true))
        }

        if (existing == null) {
            val newItem = DownloadItem(
                id = UUID.randomUUID().toString(),
                url = "file://" + file.absolutePath,
                title = title,
                formatId = ext,
                extension = ext,
                isAudioOnly = false,
                isCombined = true,
                fileSizeBytes = file.length(),
                downloadedBytes = file.length(),
                progress = 100,
                downloadSpeed = "Done",
                status = DownloadStatus.COMPLETED,
                timestamp = file.lastModified(),
                savedPath = file.absolutePath,
                savedUri = "file://" + file.absolutePath
            )
            _downloadItems.value = listOf(newItem) + _downloadItems.value
            persist(context)
        }
    }
}

fun sanitizeFileName(name: String, maxUtf8Bytes: Int = 180): String {
    val cleaned = name.replace(Regex("""[\\/:*?"<>|]"""), "_").trim()
    if (cleaned.toByteArray(Charsets.UTF_8).size <= maxUtf8Bytes) {
        return cleaned.ifEmpty { "video" }
    }
    val sb = StringBuilder()
    var currentBytes = 0
    var i = 0
    while (i < cleaned.length) {
        val cp = cleaned.codePointAt(i)
        val charCount = Character.charCount(cp)
        val substr = cleaned.substring(i, i + charCount)
        val cpBytes = substr.toByteArray(Charsets.UTF_8).size
        if (currentBytes + cpBytes > maxUtf8Bytes) break
        sb.append(substr)
        currentBytes += cpBytes
        i += charCount
    }
    return sb.toString().trim().trimEnd('.').ifEmpty { "video" }
}

fun deriveYouTubeThumbnail(url: String): String {
    val vIdMatch = Regex("""(?:v=|\/|youtu\.be\/)([a-zA-Z0-9_-]{11})""").find(url)
    val vId = vIdMatch?.groupValues?.get(1)
    return if (!vId.isNullOrBlank()) "https://i.ytimg.com/vi/$vId/hqdefault.jpg" else ""
}

fun deriveResolutionLabel(format: MediaFormat): String {
    if (!format.hasVideo) return "AUDIO"
    val res = format.resolution
    return when {
        res.contains("2160") || res.contains("4K") -> "4K UHD"
        res.contains("1440") || res.contains("2K") -> "2K HD"
        res.contains("1080") -> "1080P HD"
        res.contains("720") -> "720P HD"
        res.contains("480") -> "480P"
        res.contains("360") -> "360P"
        res.contains("240") -> "240P"
        res.contains("144") -> "144P"
        else -> res.ifEmpty { "HD" }
    }
}

fun deriveUniqueTitle(url: String, currentTitle: String, downloadId: String): String {
    val genericTitles = setOf(
        "facebook video", "youtube video", "instagram video", "tiktok video",
        "twitter video", "reddit video", "pinterest video", "vimeo video",
        "shared video", "video", "media", "unknown title", "unknown"
    )

    val trimmed = currentTitle.trim()
    val isGeneric = trimmed.lowercase() in genericTitles || trimmed.isBlank() || trimmed.startsWith("http", ignoreCase = true)

    if (!isGeneric) {
        return trimmed
    }

    // Extract video ID or URL path segment
    val cleanUrl = url.substringBefore("?").substringBefore("&").trimEnd('/')
    val lastSegment = cleanUrl.substringAfterLast('/').trim()

    val videoIdMatch = when {
        lastSegment.isNotBlank() && lastSegment.length in 4..35 && !lastSegment.contains("index", ignoreCase = true) && !lastSegment.contains("video", ignoreCase = true) -> lastSegment
        else -> {
            val vParam = Regex("""[?&]v=([a-zA-Z0-9_-]+)""").find(url)?.groupValues?.get(1)
            val reelParam = Regex("""/(?:reels?|r|shorts?|p)/([a-zA-Z0-9_-]+)""").find(url)?.groupValues?.get(1)
            vParam ?: reelParam
        }
    }

    val domainLabel = when {
        url.contains("facebook.com", ignoreCase = true) || url.contains("fb.watch", ignoreCase = true) -> "Facebook Video"
        url.contains("instagram.com", ignoreCase = true) || url.contains("instagr.am", ignoreCase = true) -> "Instagram Video"
        url.contains("tiktok.com", ignoreCase = true) -> "TikTok Video"
        url.contains("twitter.com", ignoreCase = true) || url.contains("x.com", ignoreCase = true) -> "Twitter Video"
        url.contains("youtube.com", ignoreCase = true) || url.contains("youtu.be", ignoreCase = true) -> "YouTube Video"
        url.contains("reddit.com", ignoreCase = true) || url.contains("redd.it", ignoreCase = true) -> "Reddit Video"
        else -> "Video"
    }

    return if (!videoIdMatch.isNullOrBlank()) {
        "$domainLabel #$videoIdMatch"
    } else {
        val shortId = downloadId.replace("-", "").take(5).uppercase()
        "$domainLabel #$shortId"
    }
}

fun ensureUniqueTitle(
    baseTitle: String,
    resolutionOrFormat: String? = null,
    existingItems: List<DownloadItem>,
    currentItemId: String? = null
): String {
    val cleanBase = baseTitle.trim()
    val otherItems = existingItems.filter { it.id != currentItemId }

    val formatSuffix = resolutionOrFormat?.trim()?.takeIf {
        it.isNotBlank() && !cleanBase.contains(it, ignoreCase = true) && !it.equals("HD", ignoreCase = true)
    }

    val titleWithFormat = if (formatSuffix != null) {
        "$cleanBase ($formatSuffix)"
    } else {
        cleanBase
    }

    val isDuplicate = otherItems.any { other ->
        other.title.trim().equals(titleWithFormat, ignoreCase = true) ||
                other.title.trim().equals(cleanBase, ignoreCase = true)
    }

    if (!isDuplicate) {
        return titleWithFormat
    }

    var counter = 2
    var candidate = "$titleWithFormat ($counter)"
    while (otherItems.any { it.title.trim().equals(candidate, ignoreCase = true) }) {
        counter++
        candidate = "$titleWithFormat ($counter)"
    }

    return candidate
}
