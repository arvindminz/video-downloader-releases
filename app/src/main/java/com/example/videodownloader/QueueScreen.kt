package com.example.videodownloader

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import java.io.File

object LocalThumbnailHelper {
    private val memoryCache = android.util.LruCache<String, android.graphics.Bitmap>(100)

    fun isEphemeralSocialThumbnail(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val lower = url.lowercase()
        return lower.contains("cdninstagram.com") ||
                lower.contains("instagram.com") ||
                lower.contains("fbcdn.net") ||
                lower.contains("facebook.com") ||
                lower.contains("tiktokcdn") ||
                lower.contains("muscdn.com")
    }

    fun getLocalThumbnailForItem(
        context: android.content.Context,
        item: DownloadItem
    ): android.graphics.Bitmap? {
        val candidates = mutableListOf<String>()
        item.savedPath?.takeIf { it.isNotBlank() }?.let { candidates.add(it) }
        item.savedUri?.takeIf { it.isNotBlank() }?.let { candidates.add(it) }
        if (item.url.startsWith("file://") || item.url.startsWith("content://")) {
            candidates.add(item.url)
        }

        for (candidate in candidates) {
            getLocalThumbnail(context, candidate, item.isAudioOnly)?.let { return it }
        }

        // Fallback: locate the downloaded file on disk in Downloads/VideoDownloader
        val safeTitle = sanitizeFileName(item.title)
        val dirs = listOf(
            File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), "VideoDownloader"),
            File(android.os.Environment.getExternalStorageDirectory(), "Download/VideoDownloader"),
            android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
        )
        for (dir in dirs) {
            if (!dir.exists()) continue
            val direct = File(dir, "$safeTitle.${item.extension}")
            if (direct.exists()) {
                getLocalThumbnail(context, direct.absolutePath, item.isAudioOnly)?.let { return it }
            }
            val matched = dir.listFiles()?.firstOrNull { f ->
                f.isFile && f.extension.equals(item.extension, ignoreCase = true) &&
                        (f.name.contains(safeTitle, ignoreCase = true) || f.name.contains(item.title, ignoreCase = true))
            }
            if (matched != null) {
                getLocalThumbnail(context, matched.absolutePath, item.isAudioOnly)?.let { return it }
            }
        }
        return null
    }

    fun getLocalThumbnail(context: android.content.Context, pathOrUri: String?, isAudio: Boolean): android.graphics.Bitmap? {
        if (pathOrUri.isNullOrBlank()) return null
        val key = "${if (isAudio) "a:" else "v:"}${pathOrUri.lowercase()}"
        memoryCache.get(key)?.let { return it }

        return try {
            val bitmap = if (isAudio) {
                val mmr = android.media.MediaMetadataRetriever()
                try {
                    if (pathOrUri.startsWith("content://")) {
                        mmr.setDataSource(context, android.net.Uri.parse(pathOrUri))
                    } else {
                        mmr.setDataSource(pathOrUri.removePrefix("file://"))
                    }
                    val art = mmr.embeddedPicture
                    if (art != null) {
                        android.graphics.BitmapFactory.decodeByteArray(art, 0, art.size)
                    } else null
                } finally {
                    try { mmr.release() } catch (_: Exception) {}
                }
            } else {
                val cleanPath = pathOrUri.removePrefix("file://")
                var bitmap: android.graphics.Bitmap? = null
                if (cleanPath.startsWith("content://")) {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                        bitmap = try {
                            context.contentResolver.loadThumbnail(
                                android.net.Uri.parse(cleanPath),
                                android.util.Size(360, 240),
                                null
                            )
                        } catch (_: Exception) { null }
                    }
                } else {
                    val file = File(cleanPath)
                    if (file.exists()) {
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                            bitmap = try {
                                android.media.ThumbnailUtils.createVideoThumbnail(
                                    file,
                                    android.util.Size(360, 240),
                                    null
                                )
                            } catch (_: Exception) { null }
                        } else {
                            @Suppress("DEPRECATION")
                            bitmap = try {
                                android.media.ThumbnailUtils.createVideoThumbnail(
                                    cleanPath,
                                    android.provider.MediaStore.Images.Thumbnails.MINI_KIND
                                )
                            } catch (_: Exception) { null }
                        }
                    }
                }
                if (bitmap == null) {
                    val mmr = android.media.MediaMetadataRetriever()
                    try {
                        if (cleanPath.startsWith("content://")) {
                            mmr.setDataSource(context, android.net.Uri.parse(cleanPath))
                        } else {
                            val f = File(cleanPath)
                            if (f.exists()) {
                                mmr.setDataSource(f.absolutePath)
                            } else {
                                mmr.setDataSource(cleanPath)
                            }
                        }
                        bitmap = mmr.getFrameAtTime(1_000_000L, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                            ?: mmr.frameAtTime
                                    ?: mmr.getFrameAtTime(0L, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    } catch (_: Exception) {
                    } finally {
                        try { mmr.release() } catch (_: Exception) {}
                    }
                }
                bitmap
            }

            if (bitmap != null) {
                memoryCache.put(key, bitmap)
            }
            bitmap
        } catch (_: Exception) {
            null
        }
    }
}

@Composable
fun QueueScreen(
    onBack: () -> Unit = {},
    onNavigateToDownloads: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = rememberAppAccentPalette()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val downloadItems by DownloadRepository.downloadItems.collectAsState()
    val maxSlots by DownloadRepository.maxConcurrentDownloads.collectAsState()

    val queueItems = remember(downloadItems) {
        downloadItems
            .filter { it.status != DownloadStatus.COMPLETED }
            .sortedWith(
                compareBy<DownloadItem> { item ->
                    when (item.status) {
                        DownloadStatus.DOWNLOADING, DownloadStatus.MERGING -> 0
                        DownloadStatus.PROCESSING, DownloadStatus.QUEUED -> 1
                        DownloadStatus.PENDING -> 2
                        DownloadStatus.PAUSED -> 3
                        DownloadStatus.FAILED -> 4
                        DownloadStatus.CANCELLED -> 5
                        DownloadStatus.COMPLETED -> 6
                    }
                }.thenByDescending { it.timestamp }
            )
    }

    val downloadingCount = queueItems.count {
        it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.MERGING
    }
    val readyCount = queueItems.count {
        it.status == DownloadStatus.PROCESSING || it.status == DownloadStatus.QUEUED
    }
    val pendingCount = queueItems.count { it.status == DownloadStatus.PENDING }
    val pausedCount = queueItems.count { it.status == DownloadStatus.PAUSED }
    val failedCount = queueItems.count { it.status == DownloadStatus.FAILED }

    val subtitleText = when {
        queueItems.isNotEmpty() -> "$downloadingCount active · ${readyCount + pendingCount} waiting · $pausedCount paused"
        else -> "Queue is clear"
    }

    val isAnyActive = downloadingCount > 0 || readyCount > 0 || pendingCount > 0
    val isAnyPaused = pausedCount > 0
    val hasClearable = queueItems.any {
        it.status == DownloadStatus.CANCELLED || it.status == DownloadStatus.FAILED
    }

    val overallProgress = remember(queueItems) {
        val tracked = queueItems.filter {
            it.status == DownloadStatus.DOWNLOADING ||
                    it.status == DownloadStatus.MERGING ||
                    it.status == DownloadStatus.PAUSED ||
                    it.status == DownloadStatus.QUEUED ||
                    it.status == DownloadStatus.PENDING
        }
        if (tracked.isEmpty()) 0f
        else (tracked.sumOf { it.progress }.toFloat() / (tracked.size * 100f)).coerceIn(0f, 1f)
    }

    BackHandler(enabled = true) {
        onBack()
    }

    var showMenu by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.canvas)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // ── Tactile Header Bar ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onBack()
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    QueueBackArrowGlyph(color = palette.textPrimary)
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Download Queue",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitleText,
                    fontSize = 12.sp,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showMenu = true }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        QueueMoreGlyph(color = palette.textPrimary)
                    }
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    modifier = Modifier
                        .widthIn(min = 224.dp)
                        .background(palette.surface)
                ) {
                    // Parallel Downloads Control (1x – 5x) inside 3-dot menu
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Parallel Downloads",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = palette.accentContainer,
                                border = BorderStroke(1.dp, palette.accentBorder)
                            ) {
                                Text(
                                    text = "$maxSlots active",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.onAccentContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(1, 2, 3, 4, 5).forEach { slot ->
                                val selected = maxSlots == slot
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (selected) palette.accent else palette.surfaceSubtle,
                                    border = BorderStroke(1.dp, if (selected) palette.accent else palette.border),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(32.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            DownloadRepository.setMaxConcurrentDownloads(context, slot)
                                            android.widget.Toast.makeText(
                                                context,
                                                "Parallel downloads set to $slot",
                                                android.widget.Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "${slot}x",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) palette.onAccent else palette.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(thickness = 1.dp, color = palette.divider)

                    DropdownMenuItem(
                        text = { Text("Pause all", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium) },
                        onClick = { showMenu = false; DownloadRepository.pauseAll(context) }
                    )
                    DropdownMenuItem(
                        text = { Text("Resume all", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium) },
                        onClick = { showMenu = false; DownloadRepository.resumeAll(context) }
                    )
                    DropdownMenuItem(
                        text = { Text("Retry failed", color = palette.accentText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) },
                        onClick = { showMenu = false; DownloadRepository.retryAllFailed(context) }
                    )
                    DropdownMenuItem(
                        text = { Text("Cancel all active", color = palette.danger, fontSize = 13.sp, fontWeight = FontWeight.Medium) },
                        onClick = { showMenu = false; DownloadRepository.cancelAll(context) }
                    )
                    DropdownMenuItem(
                        text = { Text("Clear finished / failed", color = palette.textSecondary, fontSize = 13.sp) },
                        onClick = { showMenu = false; DownloadRepository.clearCancelledAndFailed(context) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // ── Parallel Slots & Live Queue Summary Card ──
//        Surface(
//            shape = RoundedCornerShape(16.dp),
//            color = palette.surface,
//            border = BorderStroke(1.dp, palette.border),
//            modifier = Modifier.fillMaxWidth()
//        ) {
//            Column(modifier = Modifier.padding(14.dp)) {
//                Row(
//                    modifier = Modifier.fillMaxWidth(),
//                    verticalAlignment = Alignment.CenterVertically,
//                    horizontalArrangement = Arrangement.SpaceBetween
//                ) {
//                    Column {
//                        Text(
//                            text = "Parallel Downloads",
//                            fontSize = 13.sp,
//                            fontWeight = FontWeight.SemiBold,
//                            color = palette.textPrimary
//                        )
//                        Text(
//                            text = "$maxSlots active worker slots",
//                            fontSize = 11.sp,
//                            color = palette.textMuted
//                        )
//                    }
//
//                    Row(
//                        horizontalArrangement = Arrangement.spacedBy(5.dp),
//                        verticalAlignment = Alignment.CenterVertically
//                    ) {
//                        listOf(1, 2, 3, 4, 5).forEach { slot ->
//                            val selected = maxSlots == slot
//                            Surface(
//                                shape = RoundedCornerShape(9.dp),
//                                color = if (selected) palette.accent else palette.surfaceSubtle,
//                                border = BorderStroke(1.dp, if (selected) palette.accent else palette.border),
//                                modifier = Modifier
//                                    .size(width = 30.dp, height = 28.dp)
//                                    .clip(RoundedCornerShape(9.dp))
//                                    .clickable {
//                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
//                                        DownloadRepository.setMaxConcurrentDownloads(context, slot)
//                                    }
//                            ) {
//                                Box(contentAlignment = Alignment.Center) {
//                                    Text(
//                                        text = "${slot}x",
//                                        fontSize = 11.sp,
//                                        fontWeight = FontWeight.Bold,
//                                        color = if (selected) palette.onAccent else palette.textSecondary
//                                    )
//                                }
//                            }
//                        }
//                    }
//                }
//
//                if (queueItems.isNotEmpty()) {
//                    Spacer(modifier = Modifier.height(12.dp))
//                    HorizontalDivider(thickness = 1.dp, color = palette.divider)
//                    Spacer(modifier = Modifier.height(10.dp))
//
//                    Row(
//                        modifier = Modifier.fillMaxWidth(),
//                        horizontalArrangement = Arrangement.SpaceBetween,
//                        verticalAlignment = Alignment.CenterVertically
//                    ) {
//                        Text(
//                            text = "Overall queue progress",
//                            fontSize = 11.sp,
//                            fontWeight = FontWeight.Medium,
//                            color = palette.textSecondary
//                        )
//                        Text(
//                            text = "${(overallProgress * 100).toInt()}%",
//                            fontSize = 12.sp,
//                            fontWeight = FontWeight.Bold,
//                            color = palette.accentText
//                        )
//                    }
//                    Spacer(modifier = Modifier.height(6.dp))
//                    LinearProgressIndicator(
//                        progress = { overallProgress },
//                        modifier = Modifier
//                            .fillMaxWidth()
//                            .height(6.dp)
//                            .clip(RoundedCornerShape(3.dp)),
//                        color = palette.accent,
//                        trackColor = palette.surfaceSubtle
//                    )
//
//                    // Quick Bulk Action Row
//                    Spacer(modifier = Modifier.height(12.dp))
//                    Row(
//                        modifier = Modifier.fillMaxWidth(),
//                        horizontalArrangement = Arrangement.spacedBy(8.dp)
//                    ) {
//                        if (isAnyActive) {
//                            QueueActionChip(
//                                label = "Pause All",
//                                accent = palette.accent,
//                                container = palette.accentContainer,
//                                contentColor = palette.onAccentContainer,
//                                modifier = Modifier.weight(1f),
//                                onClick = { DownloadRepository.pauseAll(context) }
//                            )
//                        } else if (isAnyPaused) {
//                            QueueActionChip(
//                                label = "Resume All",
//                                accent = palette.accent,
//                                container = palette.accent,
//                                contentColor = palette.onAccent,
//                                modifier = Modifier.weight(1f),
//                                onClick = { DownloadRepository.resumeAll(context) }
//                            )
//                        }
//
//                        if (failedCount > 0) {
//                            QueueActionChip(
//                                label = "Retry ($failedCount)",
//                                accent = palette.accent,
//                                container = palette.accentContainer,
//                                contentColor = palette.onAccentContainer,
//                                modifier = Modifier.weight(1f),
//                                onClick = { DownloadRepository.retryAllFailed(context) }
//                            )
//                        }
//
//                        if (hasClearable) {
//                            QueueActionChip(
//                                label = "Clear Failed",
//                                accent = palette.border,
//                                container = palette.surfaceSubtle,
//                                contentColor = palette.textSecondary,
//                                modifier = Modifier.weight(1f),
//                                onClick = { DownloadRepository.clearCancelledAndFailed(context) }
//                            )
//                        }
//                    }
//                }
//            }
//        }

        Spacer(modifier = Modifier.height(12.dp))

        // ── Queue List or Crisp Empty State ──
        if (queueItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(palette.accentContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            QueueEmptyGlyph(color = palette.accent)
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "No active downloads",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Paste a video link on the Home tab or share from any app to add items to your queue.",
                            fontSize = 13.sp,
                            color = palette.textMuted,
                            textAlign = TextAlign.Center,
                            lineHeight = 19.sp
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.gradientBrush)
                                .clickable { onNavigateToDownloads() }
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = "Go to Completed Files",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.onAccent
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 20.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(queueItems, key = { it.id }) { item ->
                    QueueItemCard(
                        item = item,
                        onPause = { DownloadRepository.pauseDownload(context, item.id) },
                        onResume = { DownloadRepository.resumeDownload(context, item.id) },
                        onCancel = { DownloadRepository.cancelDownload(context, item.id) },
                        onRetry = { DownloadRepository.retryDownload(context, item.id) },
                        onRemove = { DownloadRepository.removeItem(context, item.id) },
                        onPrioritize = { DownloadRepository.prioritizeDownload(context, item.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueActionChip(
    label: String,
    accent: Color,
    container: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = container,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ItemThumbnailPreview(
    item: DownloadItem,
    modifier: Modifier = Modifier
) {
    val palette = rememberAppAccentPalette()
    val context = LocalContext.current
    val isApk = remember(item) { item.extension.equals("apk", ignoreCase = true) }

    if (isApk) {
        ApkThumbnailLogo(modifier = modifier.width(104.dp).height(62.dp))
        return
    }

    val remoteThumbnailUrl = remember(item) {
        if (item.thumbnailUrl.isNotBlank()) item.thumbnailUrl
        else if (item.url.isNotBlank() && !item.url.startsWith("file://")) deriveYouTubeThumbnail(item.url)
        else ""
    }

    val isEphemeralSocial = remember(remoteThumbnailUrl, item.url) {
        LocalThumbnailHelper.isEphemeralSocialThumbnail(remoteThumbnailUrl) ||
                LocalThumbnailHelper.isEphemeralSocialThumbnail(item.url)
    }

    var remoteLoadFailed by remember(item.id, remoteThumbnailUrl) { mutableStateOf(false) }

    var localBitmap by remember(item.id, item.savedPath, item.savedUri) {
        mutableStateOf<android.graphics.Bitmap?>(null)
    }

    LaunchedEffect(item.id, item.savedPath, item.savedUri, item.url, item.status) {
        if (item.status == DownloadStatus.COMPLETED || !item.savedPath.isNullOrBlank() || !item.savedUri.isNullOrBlank()) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val bmp = LocalThumbnailHelper.getLocalThumbnailForItem(context, item)
                if (bmp != null) {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        localBitmap = bmp
                    }
                }
            }
        }
    }

    val resolutionText = remember(item) {
        if (item.resolutionLabel.isNotBlank()) item.resolutionLabel else {
            if (item.isAudioOnly) "AUDIO"
            else if (item.formatId.contains("2160") || item.formatId.contains("4k", ignoreCase = true)) "4K UHD"
            else if (item.formatId.contains("1440") || item.formatId.contains("2k", ignoreCase = true)) "2K HD"
            else if (item.formatId.contains("1080")) "1080P"
            else if (item.formatId.contains("720")) "720P"
            else if (item.formatId.contains("480")) "480P"
            else if (item.formatId.contains("360")) "360P"
            else if (item.formatId.contains("240")) "240P"
            else if (item.formatId.contains("144")) "144P"
            else "HD"
        }
    }

    val durationText = remember(item) {
        if (item.durationSeconds > 0) formatDuration(item.durationSeconds) else ""
    }

    val localImagePath = remember(item.savedPath, item.savedUri, item.url, item.extension) {
        val imgExts = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")
        val candidates = listOfNotNull(item.savedPath, item.savedUri, item.url.removePrefix("file://"))
        candidates.firstOrNull { path ->
            val ext = path.substringAfterLast(".", "").lowercase()
            ext in imgExts || item.extension.lowercase() in imgExts
        }
    }

    val preferLocalFrame = localBitmap != null &&
            (remoteThumbnailUrl.isBlank() || remoteLoadFailed || (isEphemeralSocial && !item.isAudioOnly))

    Box(
        modifier = modifier
            .width(104.dp)
            .height(62.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surfaceSubtle)
    ) {
        // Base layer: extracted local video frame, image file, or placeholder glyph (never blank!)
        if (localImagePath != null) {
            AsyncImage(
                model = File(localImagePath),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (localBitmap != null) {
            Image(
                bitmap = localBitmap!!.asImageBitmap(),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                QueueMediaPlaceholderGlyph(
                    isAudio = item.isAudioOnly,
                    color = palette.accent
                )
            }
        }

        // Overlay remote thumbnail when valid; if it expires (Instagram/Facebook CDN) or fails, localBitmap shines through
        if (remoteThumbnailUrl.isNotBlank() && !remoteLoadFailed && !preferLocalFrame) {
            AsyncImage(
                model = remoteThumbnailUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                onError = { remoteLoadFailed = true },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Top-Right: CC Subtitle Badge
        if (!isApk && item.hasSubtitles) {
            Surface(
                shape = RoundedCornerShape(topEnd = 10.dp, bottomStart = 6.dp),
                color = palette.accent,
                modifier = Modifier.align(Alignment.TopEnd)
            ) {
                Text(
                    text = "CC",
                    color = palette.onAccent,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }

        // Bottom-Left: Resolution Badge
        if (resolutionText.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(bottomStart = 10.dp, topEnd = 6.dp),
                color = Color.Black.copy(alpha = 0.80f),
                modifier = Modifier.align(Alignment.BottomStart)
            ) {
                Text(
                    text = resolutionText,
                    color = if (resolutionText.contains("HD") || resolutionText.contains("4K")) Color(0xFFFDE047) else Color.White,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }

        // Bottom-Right: Duration Badge
        if (!isApk && durationText.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(bottomEnd = 10.dp, topStart = 6.dp),
                color = Color.Black.copy(alpha = 0.80f),
                modifier = Modifier.align(Alignment.BottomEnd)
            ) {
                Text(
                    text = durationText,
                    color = Color.White,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
fun QueueItemCard(
    item: DownloadItem,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onRemove: () -> Unit,
    onPrioritize: (() -> Unit)? = null
) {
    val palette = rememberAppAccentPalette()
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }

    val isDownloading = item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.MERGING
    val isPaused = item.status == DownloadStatus.PAUSED
    val isFailed = item.status == DownloadStatus.FAILED
    val isWaiting = item.status == DownloadStatus.PENDING || item.status == DownloadStatus.QUEUED

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = palette.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isDownloading) palette.accentBorder else palette.border
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ItemThumbnailPreview(item = item)

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    val sizeText = when {
                        item.fileSizeBytes > 0 && item.downloadedBytes > 0 ->
                            "${formatFileSize(item.downloadedBytes)} / ${formatFileSize(item.fileSizeBytes)}"
                        item.fileSizeBytes > 0 -> formatFileSize(item.fileSizeBytes)
                        else -> "Calculating size"
                    }

                    Text(
                        text = "$sizeText · ${item.extension.uppercase()} · ${formatItemDate(item.timestamp)}",
                        fontSize = 11.sp,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        StatusBadge(status = item.status)

                        val speedStatusText = when (item.status) {
                            DownloadStatus.DOWNLOADING, DownloadStatus.MERGING -> "${item.downloadSpeed} · ${item.progress}%"
                            DownloadStatus.PAUSED -> "${item.progress}% paused"
                            DownloadStatus.FAILED -> item.errorMessage ?: "Tap retry"
                            else -> item.downloadSpeed.ifBlank { "Waiting" }
                        }
                        Text(
                            text = speedStatusText,
                            fontSize = 11.sp,
                            color = if (isFailed) palette.danger else palette.accentText,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Quick Primary Action (Pause / Resume / Retry)
                if (isDownloading || isPaused || isFailed) {
                    Surface(
                        shape = CircleShape,
                        color = if (isFailed) palette.dangerContainer else palette.accentContainer,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable {
                                when {
                                    isDownloading -> onPause()
                                    isPaused -> onResume()
                                    isFailed -> onRetry()
                                }
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            when {
                                isDownloading -> QueuePauseGlyph(color = palette.accent)
                                isPaused -> QueuePlayGlyph(color = palette.accent)
                                else -> QueueRetryGlyph(color = palette.danger)
                            }
                        }
                    }
                }

                // Overflow Menu
                Box {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable { showMenu = true },
                        contentAlignment = Alignment.Center
                    ) {
                        QueueMoreGlyph(color = palette.textMuted)
                    }

                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        modifier = Modifier.background(palette.surface)
                    ) {
                        if (isDownloading) {
                            DropdownMenuItem(
                                text = { Text("Pause download", color = palette.textPrimary, fontSize = 13.sp) },
                                onClick = { showMenu = false; onPause() }
                            )
                        } else if (isPaused) {
                            DropdownMenuItem(
                                text = { Text("Resume download", color = palette.accentText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) },
                                onClick = { showMenu = false; onResume() }
                            )
                        } else if (isFailed) {
                            DropdownMenuItem(
                                text = { Text("Retry download", color = palette.accentText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) },
                                onClick = { showMenu = false; onRetry() }
                            )
                        }
                        if (isWaiting && onPrioritize != null) {
                            DropdownMenuItem(
                                text = { Text("Move to top of queue", color = palette.accentText, fontSize = 13.sp, fontWeight = FontWeight.Medium) },
                                onClick = { showMenu = false; onPrioritize() }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Cancel download", color = palette.textSecondary, fontSize = 13.sp) },
                            onClick = { showMenu = false; onCancel() }
                        )
                        DropdownMenuItem(
                            text = { Text("Remove from list", color = palette.danger, fontSize = 13.sp) },
                            onClick = { showMenu = false; onRemove() }
                        )
                    }
                }
            }

            if (isDownloading || isPaused) {
                Spacer(modifier = Modifier.height(10.dp))
                val chunksCount = SettingsRepository.getChunkCount(context)
                ChunkedProgressBar(
                    progressPercent = item.progress,
                    status = item.status,
                    numChunks = chunksCount,
                    chunkProgresses = item.chunkProgresses,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun ChunkedProgressBar(
    progressPercent: Int,
    status: DownloadStatus,
    numChunks: Int,
    chunkProgresses: List<Float> = emptyList(),
    modifier: Modifier = Modifier
) {
    val palette = rememberAppAccentPalette()
    val activeColor = when (status) {
        DownloadStatus.DOWNLOADING -> palette.accent
        DownloadStatus.MERGING -> palette.accentEnd
        DownloadStatus.PAUSED -> palette.textMuted
        DownloadStatus.FAILED -> palette.danger
        else -> palette.accent
    }

    val trackColor = palette.surfaceSubtle
    val safeChunks = numChunks.coerceIn(1, 16)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val totalProgressFraction = (progressPercent / 100f).coerceIn(0f, 1f)

        for (i in 0 until safeChunks) {
            val chunkFraction = if (chunkProgresses.size == safeChunks) {
                chunkProgresses[i].coerceIn(0f, 1f)
            } else {
                val chunkStart = i.toFloat() / safeChunks
                val chunkEnd = (i + 1).toFloat() / safeChunks
                when {
                    totalProgressFraction >= chunkEnd -> 1f
                    totalProgressFraction <= chunkStart -> 0f
                    else -> (totalProgressFraction - chunkStart) / (chunkEnd - chunkStart)
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(trackColor)
            ) {
                if (chunkFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(chunkFraction)
                            .background(activeColor)
                    )
                }
            }
        }
    }
}

@Composable
fun StatusBadge(status: DownloadStatus) {
    val palette = rememberAppAccentPalette()
    val (label, bg, fg) = when (status) {
        DownloadStatus.DOWNLOADING -> Triple("Downloading", palette.accentContainer, palette.onAccentContainer)
        DownloadStatus.MERGING -> Triple("Merging", palette.accentContainer, palette.onAccentContainer)
        DownloadStatus.PROCESSING -> Triple("Processing", Color(0xFFFEF3C7), Color(0xFF92400E))
        DownloadStatus.QUEUED, DownloadStatus.PENDING -> Triple("Queued", palette.surfaceSubtle, palette.textSecondary)
        DownloadStatus.PAUSED -> Triple("Paused", palette.surfaceSubtle, palette.textSecondary)
        DownloadStatus.COMPLETED -> Triple("Done", palette.successContainer, palette.onSuccessContainer)
        DownloadStatus.FAILED -> Triple("Failed", palette.dangerContainer, palette.danger)
        DownloadStatus.CANCELLED -> Triple("Cancelled", palette.surfaceSubtle, palette.textMuted)
    }

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bg
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

fun formatItemDate(timestamp: Long): String {
    return try {
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
        sdf.format(java.util.Date(timestamp))
    } catch (_: Exception) {
        "2026-11-18"
    }
}

// ── Self-Contained Vector Glyphs ──

@Composable
private fun QueueBackArrowGlyph(color: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val cy = size.height / 2f
        drawLine(color, Offset(size.width * 0.80f, cy), Offset(size.width * 0.22f, cy), strokeWidth = stroke.width, cap = StrokeCap.Round)
        val path = Path().apply {
            moveTo(size.width * 0.46f, size.height * 0.24f)
            lineTo(size.width * 0.20f, cy)
            lineTo(size.width * 0.46f, size.height * 0.76f)
        }
        drawPath(path, color = color, style = stroke)
    }
}

@Composable
private fun QueueMoreGlyph(color: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val cx = size.width / 2f
        val r = 1.6.dp.toPx()
        drawCircle(color, r, Offset(cx, size.height * 0.24f))
        drawCircle(color, r, Offset(cx, size.height * 0.50f))
        drawCircle(color, r, Offset(cx, size.height * 0.76f))
    }
}

@Composable
private fun QueuePauseGlyph(color: Color) {
    Canvas(modifier = Modifier.size(14.dp)) {
        val barW = size.width * 0.24f
        val barH = size.height * 0.64f
        val top = size.height * 0.18f
        drawRoundRect(color, Offset(size.width * 0.20f, top), Size(barW, barH), CornerRadius(1.5.dp.toPx()))
        drawRoundRect(color, Offset(size.width * 0.56f, top), Size(barW, barH), CornerRadius(1.5.dp.toPx()))
    }
}

@Composable
private fun QueuePlayGlyph(color: Color) {
    Canvas(modifier = Modifier.size(14.dp)) {
        val path = Path().apply {
            moveTo(size.width * 0.28f, size.height * 0.18f)
            lineTo(size.width * 0.82f, size.height * 0.50f)
            lineTo(size.width * 0.28f, size.height * 0.82f)
            close()
        }
        drawPath(path, color = color)
    }
}

@Composable
private fun QueueRetryGlyph(color: Color) {
    Canvas(modifier = Modifier.size(15.dp)) {
        val stroke = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val inset = size.width * 0.16f
        drawArc(
            color = color,
            startAngle = -55f,
            sweepAngle = 285f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = Size(size.width - inset * 2f, size.height - inset * 2f),
            style = stroke
        )
    }
}

@Composable
private fun QueueEmptyGlyph(color: Color) {
    Canvas(modifier = Modifier.size(26.dp)) {
        val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val cx = size.width / 2f
        drawLine(color, Offset(cx, size.height * 0.18f), Offset(cx, size.height * 0.62f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        val chevron = Path().apply {
            moveTo(cx - size.width * 0.20f, size.height * 0.45f)
            lineTo(cx, size.height * 0.65f)
            lineTo(cx + size.width * 0.20f, size.height * 0.45f)
        }
        drawPath(chevron, color = color, style = stroke)
        drawLine(color, Offset(size.width * 0.20f, size.height * 0.82f), Offset(size.width * 0.80f, size.height * 0.82f), strokeWidth = stroke.width, cap = StrokeCap.Round)
    }
}

@Composable
private fun QueueMediaPlaceholderGlyph(isAudio: Boolean, color: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        if (isAudio) {
            val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawCircle(color, 3.dp.toPx(), Offset(size.width * 0.34f, size.height * 0.72f))
            drawLine(color, Offset(size.width * 0.46f, size.height * 0.72f), Offset(size.width * 0.46f, size.height * 0.24f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawLine(color, Offset(size.width * 0.46f, size.height * 0.24f), Offset(size.width * 0.76f, size.height * 0.32f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        } else {
            val path = Path().apply {
                moveTo(size.width * 0.34f, size.height * 0.24f)
                lineTo(size.width * 0.78f, size.height * 0.50f)
                lineTo(size.width * 0.34f, size.height * 0.76f)
                close()
            }
            drawPath(path, color = color)
        }
    }
}

@Preview(showBackground = true)
@Composable
fun QueueScreenPreview() {
    com.example.videodownloader.ui.theme.VideoDownloaderTheme {
        QueueScreen(onBack = {})
    }
}
