package com.example.videodownloader

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    onOpenUrlAndFetchFormats: (String) -> Unit = {},
    onPlayLocalVideo: (DownloadItem) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = rememberAppAccentPalette()
    val context = LocalContext.current
    val downloadItems by DownloadRepository.downloadItems.collectAsState()

    // Auto-sync storage folder off the main thread to verify existing files and purge deleted ones
    LaunchedEffect(Unit) {
        DownloadRepository.syncWithStorageFolderAsync(context, force = false)
    }

    // Completed Downloaded items + Active Music Conversions & APK updates listed at top
    val downloadedItems = remember(downloadItems) {
        downloadItems
            .filter { item ->
                item.status == DownloadStatus.COMPLETED ||
                        ((item.isAudioOnly || item.extension.equals("mp3", ignoreCase = true) || item.extension.equals("apk", ignoreCase = true)) &&
                                (item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.MERGING || item.status == DownloadStatus.PROCESSING || item.status == DownloadStatus.PENDING))
            }
            .sortedWith(
                compareBy<DownloadItem> { item ->
                    if (item.status != DownloadStatus.COMPLETED) 0 else 1
                }.thenByDescending { it.timestamp }
            )
    }

    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isSelectionMode by remember { mutableStateOf(false) }

    BackHandler(enabled = isSelectionMode) {
        selectedIds = emptySet()
        isSelectionMode = false
    }

    val allSelected = downloadedItems.isNotEmpty() && selectedIds.size == downloadedItems.size
    val isAnySelected = selectedIds.isNotEmpty()

    LaunchedEffect(selectedIds) {
        if (selectedIds.isEmpty()) {
            isSelectionMode = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.canvas)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // ── Top Header Bar ───────────────────────────────────────────
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isSelectionMode) "${selectedIds.size} Selected" else "Downloaded Files",
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    color = palette.textPrimary
                )
                Text(
                    text = if (downloadedItems.isNotEmpty()) "${downloadedItems.size} items in Downloads/VideoDownloader" else "No completed downloads",
                    fontSize = 12.sp,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (downloadedItems.isNotEmpty() && !isSelectionMode) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            selectedIds = emptySet()
                            DownloadRepository.clearCompleted(context)
                        }
                ) {
                    Text(
                        text = "Clear List",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // ── Selection Action Bar ───────
        if (downloadedItems.isNotEmpty() && isSelectionMode) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.accentContainer,
                border = BorderStroke(1.dp, palette.accentBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                if (allSelected) {
                                    selectedIds = emptySet()
                                    isSelectionMode = false
                                } else {
                                    selectedIds = downloadedItems.map { it.id }.toSet()
                                }
                            }
                            .padding(end = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .clickable {
                                    selectedIds = emptySet()
                                    isSelectionMode = false
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            DownloadsCloseGlyph(color = palette.onAccentContainer)
                        }
                        Checkbox(
                            checked = allSelected,
                            onCheckedChange = { checked ->
                                if (checked) {
                                    selectedIds = downloadedItems.map { it.id }.toSet()
                                } else {
                                    selectedIds = emptySet()
                                    isSelectionMode = false
                                }
                            },
                            colors = CheckboxDefaults.colors(
                                checkedColor = palette.accent,
                                checkmarkColor = palette.onAccent
                            ),
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (allSelected) "Deselect" else "Select All",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = palette.onAccentContainer
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        var showBulkMenu by remember { mutableStateOf(false) }
                        val selectedItemsList = remember(downloadedItems, selectedIds) {
                            downloadedItems.filter { selectedIds.contains(it.id) }
                        }

                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = palette.dangerContainer,
                            border = BorderStroke(1.dp, palette.dangerBorder),
                            modifier = Modifier
                                .height(32.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .clickable(enabled = isAnySelected) {
                                    selectedIds.forEach { id ->
                                        DownloadRepository.removeItem(context, id)
                                    }
                                    selectedIds = emptySet()
                                    isSelectionMode = false
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                Text(
                                    text = "Delete",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.danger
                                )
                            }
                        }

                        Box {
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = palette.surface,
                                border = BorderStroke(1.dp, palette.accentBorder),
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable(enabled = isAnySelected) { showBulkMenu = true }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    DownloadsMoreGlyph(color = palette.onAccentContainer)
                                }
                            }

                            DropdownMenu(
                                expanded = showBulkMenu,
                                onDismissRequest = { showBulkMenu = false },
                                modifier = Modifier.background(palette.surface)
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Share selected (${selectedItemsList.size})", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium) },
                                    onClick = {
                                        showBulkMenu = false
                                        shareMultipleDownloadedFiles(context, selectedItemsList)
                                    }
                                )
                                val convertibleVideos = selectedItemsList.filter {
                                    !it.isAudioOnly &&
                                            !it.extension.equals("apk", ignoreCase = true) &&
                                            !it.extension.equals("mp3", ignoreCase = true)
                                }
                                if (convertibleVideos.isNotEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("Convert to MP3 (${convertibleVideos.size})", color = palette.accentText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) },
                                        onClick = {
                                            showBulkMenu = false
                                            convertibleVideos.forEach { item ->
                                                DownloadRepository.convertToMusic(context, item)
                                            }
                                            Toast.makeText(context, "Converting ${convertibleVideos.size} file(s) to MP3...", Toast.LENGTH_SHORT).show()
                                            selectedIds = emptySet()
                                            isSelectionMode = false
                                        }
                                    )
                                }
                                HorizontalDivider(thickness = 1.dp, color = palette.divider)
                                DropdownMenuItem(
                                    text = { Text("Delete permanently", color = palette.danger, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) },
                                    onClick = {
                                        showBulkMenu = false
                                        selectedItemsList.forEach { item ->
                                            DownloadRepository.deletePermanently(context, item.id)
                                        }
                                        Toast.makeText(context, "Permanently deleted ${selectedItemsList.size} file(s)", Toast.LENGTH_SHORT).show()
                                        selectedIds = emptySet()
                                        isSelectionMode = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }

        // ── Download List Page Content ───────────────────────────────
        if (downloadedItems.isEmpty()) {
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
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(palette.accentContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            DownloadsFolderGlyph(color = palette.accent)
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "No downloaded files yet",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Completed videos, audio tracks, and updates saved to Downloads/VideoDownloader will appear here.",
                            fontSize = 13.sp,
                            color = palette.textMuted,
                            textAlign = TextAlign.Center,
                            lineHeight = 19.sp
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(downloadedItems, key = { it.id }) { item ->
                    val isSelected = selectedIds.contains(item.id)
                    DownloadedItemCard(
                        item = item,
                        isSelected = isSelected,
                        isSelectionMode = isSelectionMode,
                        onToggleSelect = {
                            selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                        },
                        onLongClickSelect = {
                            isSelectionMode = true
                            selectedIds = selectedIds + item.id
                        },
                        onOpen = { openDownloadedFile(context, item, onPlayLocalVideo) },
                        onShare = { shareDownloadedFile(context, item) },
                        onRemove = {
                            selectedIds = selectedIds - item.id
                            DownloadRepository.removeItem(context, item.id)
                        },
                        onOpenUrlAndFetchFormats = onOpenUrlAndFetchFormats
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DownloadedItemCard(
    item: DownloadItem,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onToggleSelect: () -> Unit,
    onLongClickSelect: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onRemove: () -> Unit,
    onOpenUrlAndFetchFormats: (String) -> Unit = {}
) {
    val palette = rememberAppAccentPalette()
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var newTitleText by remember(item.title) { mutableStateOf(item.title) }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = palette.surface,
            title = {
                Text(
                    text = "Rename File",
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            },
            text = {
                OutlinedTextField(
                    value = newTitleText,
                    onValueChange = { newTitleText = it },
                    label = { Text("Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newTitleText.isNotBlank()) {
                            DownloadRepository.renameItem(context, item.id, newTitleText.trim())
                            showRenameDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    )
                ) {
                    Text("Save", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showRenameDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .combinedClickable(
                onClick = {
                    if (isSelectionMode) {
                        onToggleSelect()
                    } else if (item.status == DownloadStatus.COMPLETED) {
                        onOpen()
                    }
                },
                onLongClick = onLongClickSelect
            ),
        shape = RoundedCornerShape(15.dp),
        color = if (isSelected) palette.accentContainer else palette.surface,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) palette.accent else palette.border
        )
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isSelectionMode) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onToggleSelect() },
                        colors = CheckboxDefaults.colors(
                            checkedColor = palette.accent,
                            checkmarkColor = palette.onAccent
                        ),
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }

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

                    Spacer(modifier = Modifier.height(5.dp))

                    val sizeText = if (item.fileSizeBytes > 0) formatFileSize(item.fileSizeBytes) else "0 MB"
                    val kindTag = when {
                        item.extension.equals("apk", ignoreCase = true) -> "APK"
                        item.isAudioOnly -> "AUDIO"
                        else -> item.extension.uppercase()
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = palette.surfaceSubtle
                        ) {
                            Text(
                                text = kindTag,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.accentText,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                            )
                        }

                        if (item.status != DownloadStatus.COMPLETED) {
                            Text(
                                text = "Converting ${item.progress}%",
                                fontSize = 11.sp,
                                color = palette.accentText,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                text = "$sizeText · ${formatItemDate(item.timestamp)}",
                                fontSize = 11.sp,
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))

                // Overflow Menu Button
                Box {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable { showMenu = true },
                        contentAlignment = Alignment.Center
                    ) {
                        DownloadsMoreGlyph(color = palette.textMuted)
                    }

                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        modifier = Modifier.background(palette.surface)
                    ) {
                        DropdownMenuItem(
                            text = { Text("Share file", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium) },
                            onClick = { showMenu = false; onShare() }
                        )
                        DropdownMenuItem(
                            text = { Text("Rename", color = palette.textPrimary, fontSize = 13.sp) },
                            onClick = { showMenu = false; showRenameDialog = true }
                        )
                        if (!item.isAudioOnly && !item.extension.equals("apk", ignoreCase = true)) {
                            DropdownMenuItem(
                                text = { Text("Convert to MP3 audio", color = palette.accentText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) },
                                onClick = {
                                    showMenu = false
                                    DownloadRepository.convertToMusic(context, item)
                                }
                            )
                        }
                        if (item.url.isNotBlank() && !item.url.startsWith("file://")) {
                            DropdownMenuItem(
                                text = { Text("Other resolutions", color = palette.textPrimary, fontSize = 13.sp) },
                                onClick = {
                                    showMenu = false
                                    onOpenUrlAndFetchFormats(item.url)
                                }
                            )
                        }
                        HorizontalDivider(thickness = 1.dp, color = palette.divider)
                        DropdownMenuItem(
                            text = { Text("Remove from list", color = palette.textSecondary, fontSize = 13.sp) },
                            onClick = { showMenu = false; onRemove() }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete permanently", color = palette.danger, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) },
                            onClick = {
                                showMenu = false
                                deletePermanently(context, item)
                                onRemove()
                            }
                        )
                    }
                }
            }

            // Active Conversion / Download Progress Bar
            if (item.status != DownloadStatus.COMPLETED) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { (item.progress / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = palette.accent,
                    trackColor = palette.surfaceSubtle
                )
            }
        }
    }
}

@Composable
private fun DownloadsMoreGlyph(color: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val cx = size.width / 2f
        val r = 1.6.dp.toPx()
        drawCircle(color, r, Offset(cx, size.height * 0.24f))
        drawCircle(color, r, Offset(cx, size.height * 0.50f))
        drawCircle(color, r, Offset(cx, size.height * 0.76f))
    }
}

@Composable
private fun DownloadsCloseGlyph(color: Color) {
    Canvas(modifier = Modifier.size(14.dp)) {
        val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        val pad = size.width * 0.20f
        drawLine(color, Offset(pad, pad), Offset(size.width - pad, size.height - pad), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(color, Offset(size.width - pad, pad), Offset(pad, size.height - pad), strokeWidth = stroke.width, cap = StrokeCap.Round)
    }
}

@Composable
private fun DownloadsFolderGlyph(color: Color) {
    Canvas(modifier = Modifier.size(26.dp)) {
        val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.14f, h * 0.28f)
            lineTo(w * 0.42f, h * 0.28f)
            lineTo(w * 0.52f, h * 0.38f)
            lineTo(w * 0.86f, h * 0.38f)
            lineTo(w * 0.86f, h * 0.78f)
            lineTo(w * 0.14f, h * 0.78f)
            close()
        }
        drawPath(path, color = color, style = stroke)
    }
}

fun openDownloadedFile(
    context: Context,
    item: DownloadItem,
    onPlayLocalVideo: (DownloadItem) -> Unit = {}
) {
    val extLower = item.extension.lowercase()
    val isPlayableMedia = !extLower.equals("apk", ignoreCase = true) && (
            extLower in setOf("mp4", "mkv", "webm", "3gp", "mov", "mp3", "m4a", "opus", "aac", "wav", "ogg") ||
                    item.isAudioOnly
            )
    val useInbuilt = SettingsRepository.getUseInbuiltPlayer(context)

    if (useInbuilt && isPlayableMedia && item.status == DownloadStatus.COMPLETED) {
        onPlayLocalVideo(item)
        return
    }

    try {
        val mimeType = when (item.extension.lowercase()) {
            "mp4", "webm", "mkv", "3gp", "mov" -> "video/*"
            "mp3", "m4a", "opus", "aac", "wav", "flac" -> "audio/*"
            "jpg", "jpeg", "png", "webp", "gif", "bmp" -> "image/*"
            "apk" -> "application/vnd.android.package-archive"
            else -> "*/*"
        }

        // 1. Try savedUri first (MediaStore Content URI)
        if (!item.savedUri.isNullOrBlank()) {
            try {
                val contentUri = Uri.parse(item.savedUri)
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(contentUri, mimeType)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(Intent.createChooser(intent, "Open file with"))
                return
            } catch (e: Exception) {
                Log.w("DownloadsScreen", "Opening via savedUri failed, searching file path", e)
            }
        }

        // 2. Try savedPath
        if (!item.savedPath.isNullOrBlank()) {
            val file = File(item.savedPath)
            if (file.exists()) {
                openFileWithIntent(context, file, mimeType)
                return
            }
        }

        // 3. Search target directories for matching file
        val safeTitle = sanitizeFileName(item.title)
        val possibleDirs = listOf(
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "VideoDownloader"),
            File(Environment.getExternalStorageDirectory(), "Download/VideoDownloader"),
            File(Environment.getExternalStorageDirectory(), "Download/Download/VideoDownloader"),
            File(Environment.getExternalStorageDirectory(), "VideoDownloader"),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        )

        var foundFile: File? = null
        for (dir in possibleDirs) {
            if (!dir.exists()) continue

            val exact = File(dir, "$safeTitle.${item.extension}")
            if (exact.exists()) {
                foundFile = exact
                break
            }

            val original = File(dir, "${item.title}.${item.extension}")
            if (original.exists()) {
                foundFile = original
                break
            }

            val matchedInDir = dir.listFiles()?.firstOrNull { f ->
                f.isFile && f.extension.equals(item.extension, ignoreCase = true) &&
                        (f.name.contains(safeTitle, ignoreCase = true) || f.name.contains(item.title, ignoreCase = true))
            }
            if (matchedInDir != null) {
                foundFile = matchedInDir
                break
            }
        }

        if (foundFile != null && foundFile.exists()) {
            openFileWithIntent(context, foundFile, mimeType)
        } else {
            Toast.makeText(
                context,
                "File not found in Downloads/VideoDownloader folder",
                Toast.LENGTH_SHORT
            ).show()
        }
    } catch (e: Exception) {
        Log.e("DownloadsScreen", "Failed to open file", e)
        Toast.makeText(
            context,
            "Could not open file: ${e.message}",
            Toast.LENGTH_SHORT
        ).show()
    }
}

private fun openFileWithIntent(context: Context, file: File, mimeType: String) {
    val authority = "${context.packageName}.provider"
    val uri = FileProvider.getUriForFile(context, authority, file)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, mimeType)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(Intent.createChooser(intent, "Open file with"))
}

private fun getShareUriForItem(context: Context, item: DownloadItem): Uri? {
    var shareUri: Uri? = null

    if (!item.savedUri.isNullOrBlank()) {
        try {
            shareUri = Uri.parse(item.savedUri)
        } catch (_: Exception) {}
    }

    if (shareUri == null && !item.savedPath.isNullOrBlank()) {
        val file = File(item.savedPath)
        if (file.exists()) {
            val authority = "${context.packageName}.provider"
            shareUri = FileProvider.getUriForFile(context, authority, file)
        }
    }

    if (shareUri == null) {
        val safeTitle = sanitizeFileName(item.title)
        val possibleDirs = listOf(
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "VideoDownloader"),
            File(Environment.getExternalStorageDirectory(), "Download/VideoDownloader"),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        )
        for (dir in possibleDirs) {
            if (!dir.exists()) continue
            val exact = File(dir, "$safeTitle.${item.extension}")
            if (exact.exists()) {
                val authority = "${context.packageName}.provider"
                shareUri = FileProvider.getUriForFile(context, authority, exact)
                break
            }
        }
    }

    return shareUri
}

fun shareDownloadedFile(context: Context, item: DownloadItem) {
    try {
        val mimeType = when (item.extension.lowercase()) {
            "mp4", "webm", "mkv" -> "video/*"
            "mp3", "m4a", "opus" -> "audio/*"
            else -> "*/*"
        }

        val shareUri = getShareUriForItem(context, item)

        if (shareUri != null) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, shareUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Share file via"))
        } else {
            Toast.makeText(context, "File not found in Downloads folder", Toast.LENGTH_SHORT).show()
        }
    } catch (e: Exception) {
        Log.e("DownloadsScreen", "Failed to share file", e)
        Toast.makeText(context, "Could not share file: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}

private fun deletePermanently(context: Context, item: DownloadItem) {
    try {
        if (!item.savedPath.isNullOrBlank()) {
            val file = File(item.savedPath)
            if (file.exists()) {
                file.delete()
            }
        }
        if (!item.savedUri.isNullOrBlank()) {
            try {
                val uri = Uri.parse(item.savedUri)
                context.contentResolver.delete(uri, null, null)
            } catch (_: Exception) {}
        }
        Toast.makeText(context, "File permanently deleted from disk", Toast.LENGTH_SHORT).show()
    } catch (e: Exception) {
        Log.e("DownloadsScreen", "Failed to delete file permanently", e)
    }
}

fun shareMultipleDownloadedFiles(context: Context, items: List<DownloadItem>) {
    try {
        val uris = ArrayList<Uri>()
        items.forEach { item ->
            val uri = getShareUriForItem(context, item)
            if (uri != null) {
                uris.add(uri)
            }
        }

        if (uris.isNotEmpty()) {
            val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Share ${uris.size} files via"))
        } else {
            Toast.makeText(context, "No downloaded files found to share", Toast.LENGTH_SHORT).show()
        }
    } catch (e: Exception) {
        Log.e("DownloadsScreen", "Failed to share files", e)
        Toast.makeText(context, "Could not share files: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}

@Preview(showBackground = true)
@Composable
fun DownloadsScreenPreview() {
    com.example.videodownloader.ui.theme.VideoDownloaderTheme {
        DownloadsScreen(
            onOpenUrlAndFetchFormats = {},
            onPlayLocalVideo = {}
        )
    }
}
