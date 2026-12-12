package com.example.videodownloader

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.material.icons.rounded.Share
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import java.io.File
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

enum class MediaFilterType {
    ALL, VIDEO, AUDIO, WHATSAPP
}

/**
 * Cohesive WCAG AA accessible color tokens for MyFilesScreen,
 * harmonized with HomeScreen and MeScreen (Cool Slate + Deep Sapphire Cobalt).
 */
@Immutable
private data class MyFilesPalette(
    val canvas: Color,
    val surface: Color,
    val surfaceSubtle: Color,
    val border: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val accentBorder: Color,
    val destructive: Color,
    val destructiveContainer: Color,
    val destructiveBorder: Color
)

private val LightMyFilesPalette = MyFilesPalette(
    canvas = Color(0xFFF6F8FB),
    surface = Color(0xFFFFFFFF),
    surfaceSubtle = Color(0xFFEEF2F7),
    border = Color(0xFFE2E8F0),
    divider = Color(0xFFF1F5F9),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF64748B),
    accent = Color(0xFF1D4ED8),
    onAccent = Color(0xFFFFFFFF),
    accentContainer = Color(0xFFEFF6FF),
    onAccentContainer = Color(0xFF1E3A8A),
    accentBorder = Color(0xFFBFDBFE),
    destructive = Color(0xFFB91C1C),
    destructiveContainer = Color(0xFFFEF2F2),
    destructiveBorder = Color(0xFFFECACA)
)

private val DarkMyFilesPalette = MyFilesPalette(
    canvas = Color(0xFF0B1120),
    surface = Color(0xFF131C31),
    surfaceSubtle = Color(0xFF1C2842),
    border = Color(0xFF23314D),
    divider = Color(0xFF1E2B45),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFCBD5E1),
    textMuted = Color(0xFF94A3B8),
    accent = Color(0xFF2563EB),
    onAccent = Color(0xFFFFFFFF),
    accentContainer = Color(0xFF172554),
    onAccentContainer = Color(0xFFDBEAFE),
    accentBorder = Color(0xFF1E40AF),
    destructive = Color(0xFFF87171),
    destructiveContainer = Color(0xFF450A0A),
    destructiveBorder = Color(0xFF7F1D1D)
)

@Composable
private fun rememberMyFilesPalette(): MyFilesPalette {
    val app = rememberAppAccentPalette()
    return remember(app) {
        MyFilesPalette(
            canvas = app.canvas,
            surface = app.surface,
            surfaceSubtle = app.surfaceSubtle,
            border = app.border,
            divider = app.divider,
            textPrimary = app.textPrimary,
            textSecondary = app.textSecondary,
            textMuted = app.textMuted,
            accent = app.accent,
            onAccent = app.onAccent,
            accentContainer = app.accentContainer,
            onAccentContainer = app.onAccentContainer,
            accentBorder = app.accentBorder,
            destructive = app.danger,
            destructiveContainer = app.dangerContainer,
            destructiveBorder = app.dangerBorder
        )
    }
}

@Composable
fun MyFilesScreen(
    initialSubTab: Int = 0,
    onOpenUrlAndFetchFormats: (String) -> Unit = {},
    onPlayLocalVideo: (DownloadItem) -> Unit = {}
) {
    val context = LocalContext.current
    val downloadItems by DownloadRepository.downloadItems.collectAsState()
    val palette = rememberMyFilesPalette()

    val coroutineScope = rememberCoroutineScope()
    var isQueueDetailOpen by remember { mutableStateOf(false) }

    // Auto-restore files from storage folder off the main thread (skips redundant scans within cooldown)
    LaunchedEffect(Unit) {
        DownloadRepository.syncWithStorageFolderAsync(context, force = false)
    }

    // Filter active (downloading/queued) vs completed items
    val activeItems = remember(downloadItems) {
        downloadItems.filter { it.status != DownloadStatus.COMPLETED }
            .sortedByDescending { it.timestamp }
    }

    val completedItems = remember(downloadItems) {
        downloadItems.filter { it.status == DownloadStatus.COMPLETED }
            .sortedByDescending { it.timestamp }
    }

    val videoCount = remember(completedItems) {
        completedItems.count { !it.isAudioOnly && !it.extension.equals("mp3", ignoreCase = true) }
    }

    val audioCount = remember(completedItems) {
        completedItems.count {
            it.isAudioOnly ||
                    it.extension.equals("mp3", ignoreCase = true) ||
                    it.extension.equals("m4a", ignoreCase = true)
        }
    }

    val whatsappCount = remember(completedItems) {
        completedItems.count {
            it.title.contains("WhatsApp", ignoreCase = true) ||
                    it.url.contains("whatsapp", ignoreCase = true) ||
                    it.savedPath?.contains("WhatsApp", ignoreCase = true) == true
        }
    }

    // Filter, Search, and Multi-Select States
    var mediaFilter by remember {
        mutableStateOf(
            when (initialSubTab) {
                1 -> MediaFilterType.VIDEO
                2 -> MediaFilterType.AUDIO
                else -> MediaFilterType.ALL
            }
        )
    }
    var searchQuery by remember { mutableStateOf("") }
    var isSearchExpanded by remember { mutableStateOf(false) }

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(isSearchExpanded) {
        if (isSearchExpanded) {
            delay(120L)
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isSelectionMode by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = isSelectionMode || isSearchExpanded) {
        if (isSelectionMode) {
            selectedIds = emptySet()
            isSelectionMode = false
        } else if (isSearchExpanded) {
            searchQuery = ""
            isSearchExpanded = false
        }
    }

    var viewerInitialIndex by remember { mutableStateOf<Int?>(null) }
    var viewerImageItems by remember { mutableStateOf<List<DownloadItem>>(emptyList()) }

    fun isWhatsAppItem(item: DownloadItem): Boolean {
        val title = item.title.lowercase()
        val url = item.url.lowercase()
        val path = item.savedPath?.lowercase() ?: ""
        return title.contains("whatsapp") || url.contains("whatsapp") || path.contains("whatsapp")
    }

    fun isImageItem(item: DownloadItem): Boolean {
        val ext = item.extension.lowercase()
        val path = item.savedPath?.lowercase() ?: ""
        val imgExts = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")
        return ext in imgExts || imgExts.any { path.endsWith(".$it") }
    }

    // Filtered completed items
    val filteredCompletedItems = remember(completedItems, mediaFilter, searchQuery) {
        completedItems.filter { item ->
            val isWA = isWhatsAppItem(item)
            val isImg = isImageItem(item)
            val matchesFilter = when (mediaFilter) {
                MediaFilterType.ALL -> !isWA
                MediaFilterType.VIDEO -> !item.isAudioOnly && !isImg && !item.extension.equals("mp3", ignoreCase = true) && !isWA
                MediaFilterType.AUDIO -> (item.isAudioOnly || item.extension.equals("mp3", ignoreCase = true) || item.extension.equals("m4a", ignoreCase = true)) && !isWA
                MediaFilterType.WHATSAPP -> isWA
            }
            val matchesSearch = searchQuery.isBlank() || item.title.contains(searchQuery, ignoreCase = true)
            matchesFilter && matchesSearch
        }
    }

    // Exit selection mode cleanly if all items are removed
    LaunchedEffect(filteredCompletedItems.isEmpty()) {
        if (filteredCompletedItems.isEmpty() && isSelectionMode) {
            selectedIds = emptySet()
            isSelectionMode = false
        }
    }

    // If Queue Detail is open, show dedicated Downloading Layout
    if (isQueueDetailOpen) {
        QueueScreen(
            onBack = { isQueueDetailOpen = false },
            onNavigateToDownloads = { isQueueDetailOpen = false }
        )
        return
    }

    if (showDeleteConfirmDialog && selectedIds.isNotEmpty()) {
        val selectedCount = selectedIds.size
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            icon = {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(palette.destructiveContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = null,
                        tint = palette.destructive,
                        modifier = Modifier.size(22.dp)
                    )
                }
            },
            title = {
                Text(
                    text = "Delete $selectedCount ${if (selectedCount == 1) "File" else "Files"}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Choose an option for the $selectedCount selected ${if (selectedCount == 1) "item" else "items"}:",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )

                    // Option 1: Remove from App (keeps file on disk)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.surfaceSubtle,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                selectedIds.forEach { id ->
                                    DownloadRepository.removeItem(context, id)
                                }
                                Toast.makeText(
                                    context,
                                    "Removed $selectedCount ${if (selectedCount == 1) "item" else "items"} from app list",
                                    Toast.LENGTH_SHORT
                                ).show()
                                selectedIds = emptySet()
                                isSelectionMode = false
                                showDeleteConfirmDialog = false
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("🙈", fontSize = 18.sp)
                            Column {
                                Text(
                                    text = "Remove from App",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "Keeps actual file in Downloads/VideoDownloader folder",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                            }
                        }
                    }

                    // Option 2: Delete Permanently (erases file from disk)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.destructiveContainer,
                        border = BorderStroke(1.dp, palette.destructiveBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                selectedIds.forEach { id ->
                                    DownloadRepository.deletePermanently(context, id)
                                }
                                Toast.makeText(
                                    context,
                                    "Permanently deleted $selectedCount ${if (selectedCount == 1) "file" else "files"} from device",
                                    Toast.LENGTH_SHORT
                                ).show()
                                selectedIds = emptySet()
                                isSelectionMode = false
                                showDeleteConfirmDialog = false
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("💥", fontSize = 18.sp)
                            Column {
                                Text(
                                    text = "Delete Permanently",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.destructive
                                )
                                Text(
                                    text = "Permanently erases file from device storage",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.destructive.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showDeleteConfirmDialog = false },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Text("Cancel", fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                }
            },
            confirmButton = {},
            containerColor = palette.surface,
            shape = RoundedCornerShape(22.dp)
        )
    }

    var showBulkMoreMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
    ) {
        // ── PINNED MULTI-SELECT ACTION BAR (Always stays visible while scrolling!) ──
        AnimatedVisibility(
            visible = isSelectionMode,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            val selectedItemsList = remember(filteredCompletedItems, completedItems, selectedIds) {
                completedItems.filter { selectedIds.contains(it.id) }
            }
            val allSelected = filteredCompletedItems.isNotEmpty() &&
                    filteredCompletedItems.all { selectedIds.contains(it.id) }
            val canAct = selectedIds.isNotEmpty()

            Surface(
                color = palette.surface,
                tonalElevation = 2.dp,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.surfaceSubtle)
                                    .clickable(role = Role.Button) {
                                        selectedIds = emptySet()
                                        isSelectionMode = false
                                    }
                                    .semantics { contentDescription = "Exit selection mode" },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = null,
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Text(
                                text = "${selectedIds.size} selected",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary,
                                maxLines = 1
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TextButton(
                                onClick = {
                                    selectedIds = if (allSelected) {
                                        emptySet()
                                    } else {
                                        filteredCompletedItems.map { it.id }.toSet()
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = if (allSelected) "Deselect" else "Select all",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.accent,
                                    maxLines = 1
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (canAct) palette.destructiveContainer else palette.surfaceSubtle,
                                border = BorderStroke(
                                    1.dp,
                                    if (canAct) palette.destructiveBorder else palette.border
                                ),
                                modifier = Modifier
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = canAct, role = Role.Button) {
                                        showDeleteConfirmDialog = true
                                    }
                                    .semantics { contentDescription = "Delete selected files" }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = null,
                                        tint = if (canAct) palette.destructive else palette.textMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Delete",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (canAct) palette.destructive else palette.textMuted
                                    )
                                }
                            }

                            // 3-Dot Bulk Actions Menu (Share, Convert to MP3, Play, Clear)
                            Box {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = palette.surfaceSubtle,
                                    border = BorderStroke(1.dp, palette.border),
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(enabled = canAct, role = Role.Button) {
                                            showBulkMoreMenu = true
                                        }
                                        .semantics { contentDescription = "More selected file options" }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        MyFilesMoreDotsGlyph(
                                            color = if (canAct) palette.textPrimary else palette.textMuted
                                        )
                                    }
                                }

                                DropdownMenu(
                                    expanded = showBulkMoreMenu,
                                    onDismissRequest = { showBulkMoreMenu = false },
                                    modifier = Modifier.background(palette.surface)
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "Share files (${selectedItemsList.size})",
                                                color = palette.textPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                        },
                                        onClick = {
                                            showBulkMoreMenu = false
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
                                            text = {
                                                Text(
                                                    text = "Convert to MP3 (${convertibleVideos.size})",
                                                    color = palette.accent,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            },
                                            onClick = {
                                                showBulkMoreMenu = false
                                                convertibleVideos.forEach { item ->
                                                    DownloadRepository.convertToMusic(context, item)
                                                }
                                                Toast.makeText(
                                                    context,
                                                    "Converting ${convertibleVideos.size} video(s) to MP3...",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                                selectedIds = emptySet()
                                                isSelectionMode = false
                                            }
                                        )
                                    }

                                    val firstPlayable = selectedItemsList.firstOrNull {
                                        !it.extension.equals("apk", ignoreCase = true)
                                    }
                                    if (firstPlayable != null) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "Play in Player",
                                                    color = palette.textPrimary,
                                                    fontSize = 13.sp
                                                )
                                            },
                                            onClick = {
                                                showBulkMoreMenu = false
                                                selectedIds = emptySet()
                                                isSelectionMode = false
                                                onPlayLocalVideo(firstPlayable)
                                            }
                                        )
                                    }

                                    HorizontalDivider(thickness = 1.dp, color = palette.divider)

                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "Clear selection",
                                                color = palette.textSecondary,
                                                fontSize = 13.sp
                                            )
                                        },
                                        onClick = {
                                            showBulkMoreMenu = false
                                            selectedIds = emptySet()
                                            isSelectionMode = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = palette.accentBorder)
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ── SECTION 1: ACTIVE DOWNLOADS QUEUE PREVIEW ──
            if (activeItems.isNotEmpty()) {
                item(key = "active_downloads_card") {
                    ActiveQueuePreviewCard(
                        activeItems = activeItems,
                        palette = palette,
                        onOpenQueue = { isQueueDetailOpen = true }
                    )
                }
            }

            // ── SECTION 2: DOWNLOADED LIBRARY HEADER, FILTER TABS & SEARCH ──
            item(key = "downloaded_controls_header") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!isSelectionMode) {
                        // Standard Library Header Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Downloaded",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "${filteredCompletedItems.size} ${if (filteredCompletedItems.size == 1) "file" else "files"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textMuted
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Refresh / Sync Storage Folder Button
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = palette.surface,
                                    border = BorderStroke(1.dp, palette.border),
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(role = Role.Button) {
                                            coroutineScope.launch {
                                                val restored = DownloadRepository.syncWithStorageFolderAsync(context, force = true)
                                                if (restored > 0) {
                                                    Toast.makeText(
                                                        context,
                                                        "Found & restored $restored downloaded ${if (restored == 1) "file" else "files"}!",
                                                        Toast.LENGTH_LONG
                                                    ).show()
                                                } else {
                                                    Toast.makeText(
                                                        context,
                                                        "Storage up to date — No new files found in Downloads/VideoDownloader.",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                        }
                                        .semantics { contentDescription = "Refresh and scan downloads folder" }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "Refresh storage",
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                // Search Toggle Button
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSearchExpanded) palette.accentContainer else palette.surface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSearchExpanded) palette.accentBorder else palette.border
                                    ),
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(role = Role.Button) {
                                            if (isSearchExpanded) {
                                                searchQuery = ""
                                            }
                                            isSearchExpanded = !isSearchExpanded
                                        }
                                        .semantics {
                                            contentDescription = if (isSearchExpanded) "Close search" else "Search files"
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isSearchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                                            contentDescription = null,
                                            tint = if (isSearchExpanded) palette.accent else palette.textSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                // Multi-Select Toggle Button
                                if (filteredCompletedItems.isNotEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = palette.surface,
                                        border = BorderStroke(1.dp, palette.border),
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable(role = Role.Button) {
                                                isSelectionMode = true
                                            }
                                            .semantics { contentDescription = "Select multiple files" }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            SelectMultipleGlyph(
                                                color = palette.textSecondary,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Segmented Media Filter Bar (All / Videos / Audio / WhatsApp)
                    MediaFilterSegmentedBar(
                        selectedFilter = mediaFilter,
                        totalCount = completedItems.size,
                        videoCount = videoCount,
                        audioCount = audioCount,
                        whatsappCount = whatsappCount,
                        palette = palette,
                        onSelectFilter = { mediaFilter = it }
                    )

                    // Smoothly Animated Search Input Field
                    AnimatedVisibility(
                        visible = isSearchExpanded,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = {
                                Text(
                                    text = "Search downloaded files...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textMuted
                                )
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = palette.textPrimary
                            ),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = palette.textMuted,
                                    modifier = Modifier.size(19.dp)
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Clear,
                                            contentDescription = "Clear search",
                                            tint = palette.textMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = palette.surface,
                                unfocusedContainerColor = palette.surface,
                                focusedBorderColor = palette.accent,
                                unfocusedBorderColor = palette.border,
                                cursorColor = palette.accent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .focusRequester(focusRequester)
                        )
                    }
                }
            }

            // ── SECTION 3: COMPLETED FILES LIST OR EMPTY STATE ──
            if (filteredCompletedItems.isEmpty()) {
                item(key = "empty_files_state") {
                    val hasActiveFilters = searchQuery.isNotBlank() || mediaFilter != MediaFilterType.ALL
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 36.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.surfaceSubtle),
                                contentAlignment = Alignment.Center
                            ) {
                                FolderGlyph(
                                    color = palette.accent,
                                    modifier = Modifier.size(26.dp)
                                )
                            }

                            Text(
                                text = when {
                                    searchQuery.isNotBlank() -> "No matching files"
                                    mediaFilter == MediaFilterType.VIDEO -> "No downloaded videos"
                                    mediaFilter == MediaFilterType.AUDIO -> "No downloaded audio"
                                    else -> "No downloaded files yet"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary,
                                textAlign = TextAlign.Center
                            )

                            Text(
                                text = when {
                                    searchQuery.isNotBlank() -> "Try a different keyword or clear your search filter."
                                    mediaFilter != MediaFilterType.ALL -> "Switch back to All to see every saved file on your device."
                                    else -> "Videos and audio tracks in your Downloads/VideoDownloader folder can be re-scanned anytime."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = {
                                    coroutineScope.launch {
                                        val restored = DownloadRepository.syncWithStorageFolderAsync(context, force = true)
                                        if (restored > 0) {
                                            Toast.makeText(
                                                context,
                                                "Found & restored $restored downloaded ${if (restored == 1) "file" else "files"}!",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        } else {
                                            Toast.makeText(
                                                context,
                                                "Storage scanned — No existing files found in Downloads/VideoDownloader.",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Scan Downloads Folder", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }

                            if (hasActiveFilters) {
                                Spacer(modifier = Modifier.height(2.dp))
                                OutlinedButton(
                                    onClick = {
                                        searchQuery = ""
                                        mediaFilter = MediaFilterType.ALL
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, palette.border),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accent)
                                ) {
                                    Text("Reset filters", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            } else {
                items(filteredCompletedItems, key = { it.id }) { item ->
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
                        onOpen = {
                            if (isImageItem(item)) {
                                val images = filteredCompletedItems.filter { isImageItem(it) }
                                val idx = images.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                                viewerImageItems = images
                                viewerInitialIndex = idx
                            } else {
                                openDownloadedFile(context, item, onPlayLocalVideo)
                            }
                        },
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

        viewerInitialIndex?.let { startIndex ->
            DownloadedImageViewerDialog(
                initialIndex = startIndex,
                imageItems = viewerImageItems,
                onDismiss = { viewerInitialIndex = null },
                onShare = { shareDownloadedFile(context, it) },
                onRemove = { item ->
                    DownloadRepository.removeItem(context, item.id)
                    viewerInitialIndex = null
                }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DownloadedImageViewerDialog(
    initialIndex: Int,
    imageItems: List<DownloadItem>,
    onDismiss: () -> Unit,
    onShare: (DownloadItem) -> Unit,
    onRemove: (DownloadItem) -> Unit
) {
    val context = LocalContext.current
    val palette = rememberAppAccentPalette()
    val pagerState = androidx.compose.foundation.pager.rememberPagerState(
        initialPage = initialIndex,
        pageCount = { imageItems.size }
    )

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            color = Color.Black,
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                androidx.compose.foundation.pager.HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val item = imageItems.getOrNull(page)
                    if (item != null) {
                        val filePath = item.savedPath ?: item.savedUri ?: item.url.removePrefix("file://")
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = if (!filePath.isNullOrBlank()) File(filePath) else item.url,
                                contentDescription = item.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                val currentItem = imageItems.getOrNull(pagerState.currentPage)

                // Top Bar Overlay
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.8f), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.5f))
                        ) {
                            Icon(
                                imageVector = androidx.compose.material.icons.Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = Color.White
                            )
                        }

                        Text(
                            text = "${pagerState.currentPage + 1} / ${imageItems.size}",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (currentItem != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            IconButton(
                                onClick = { onShare(currentItem) },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.5f))
                            ) {
                                Icon(
                                    imageVector = androidx.compose.material.icons.Icons.Rounded.Share,
                                    contentDescription = "Share",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveQueuePreviewCard(
    activeItems: List<DownloadItem>,
    palette: MyFilesPalette,
    onOpenQueue: () -> Unit
) {
    val context = LocalContext.current
    val topItem = activeItems.first()
    val statusText = when (topItem.status) {
        DownloadStatus.DOWNLOADING -> "Downloading"
        DownloadStatus.MERGING -> "Merging streams…"
        DownloadStatus.PROCESSING -> "Processing…"
        DownloadStatus.PAUSED -> "Paused"
        DownloadStatus.PENDING -> "Waiting in queue…"
        else -> "In progress"
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.accentContainer,
        border = BorderStroke(1.dp, palette.accentBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClick = onOpenQueue)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Queue Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Active downloads",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.onAccentContainer
                    )
                    Text(
                        text = "· ${activeItems.size}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.accent
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Queue",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.accent
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowRight,
                        contentDescription = "Open download queue",
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Active Item Preview Card
            var topLocalBmp by remember(topItem.id, topItem.savedPath) { mutableStateOf<android.graphics.Bitmap?>(null) }
            LaunchedEffect(topItem.id, topItem.savedPath) {
                if (topItem.thumbnailUrl.isBlank()) {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        val target = topItem.savedPath ?: topItem.savedUri
                        val bmp = LocalThumbnailHelper.getLocalThumbnail(context, target, topItem.isAudioOnly)
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            topLocalBmp = bmp
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.surfaceSubtle)
                            .border(1.dp, palette.border, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!topItem.thumbnailUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = topItem.thumbnailUrl,
                                contentDescription = topItem.title,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else if (topLocalBmp != null) {
                            Image(
                                bitmap = topLocalBmp!!.asImageBitmap(),
                                contentDescription = topItem.title,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            MediaTypeGlyph(
                                isAudio = topItem.isAudioOnly,
                                color = palette.accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = topItem.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                            Text(
                                text = "${topItem.progress}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.accent
                            )
                        }

                        LinearProgressIndicator(
                            progress = { (topItem.progress / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = palette.accent,
                            trackColor = palette.surfaceSubtle
                        )
                    }
                }
            }

            if (activeItems.size > 1) {
                Text(
                    text = "+${activeItems.size - 1} more ${if (activeItems.size - 1 == 1) "item" else "items"} waiting in queue",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.onAccentContainer.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun MediaFilterSegmentedBar(
    selectedFilter: MediaFilterType,
    totalCount: Int,
    videoCount: Int,
    audioCount: Int,
    whatsappCount: Int,
    palette: MyFilesPalette,
    onSelectFilter: (MediaFilterType) -> Unit
) {
    val tabs = listOf(
        Triple(MediaFilterType.ALL, "All", totalCount),
        Triple(MediaFilterType.VIDEO, "Videos", videoCount),
        Triple(MediaFilterType.AUDIO, "Audio", audioCount),
        Triple(MediaFilterType.WHATSAPP, "WhatsApp", whatsappCount)
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.surfaceSubtle,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            tabs.forEach { (type, label, count) ->
                val isSelected = selectedFilter == type
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) palette.surface else Color.Transparent,
                    border = if (isSelected) BorderStroke(1.dp, palette.border) else null,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .semantics {
                            selected = isSelected
                            contentDescription = "Filter by $label ($count)"
                        }
                        .clickable(role = Role.Tab) {
                            onSelectFilter(type)
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) palette.textPrimary else palette.textSecondary,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "$count",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) palette.accent else palette.textMuted,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Self-contained geometric vector glyphs so MyFilesScreen requires no extra
 * icon dependencies beyond material-icons-core.
 */
@Composable
private fun FolderGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.085f
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val path = Path().apply {
            moveTo(size.width * 0.12f, size.height * 0.28f)
            lineTo(size.width * 0.12f, size.height * 0.78f)
            quadraticBezierTo(size.width * 0.12f, size.height * 0.84f, size.width * 0.18f, size.height * 0.84f)
            lineTo(size.width * 0.82f, size.height * 0.84f)
            quadraticBezierTo(size.width * 0.88f, size.height * 0.84f, size.width * 0.88f, size.height * 0.78f)
            lineTo(size.width * 0.88f, size.height * 0.36f)
            quadraticBezierTo(size.width * 0.88f, size.height * 0.30f, size.width * 0.82f, size.height * 0.30f)
            lineTo(size.width * 0.48f, size.height * 0.30f)
            lineTo(size.width * 0.38f, size.height * 0.20f)
            lineTo(size.width * 0.18f, size.height * 0.20f)
            quadraticBezierTo(size.width * 0.12f, size.height * 0.20f, size.width * 0.12f, size.height * 0.28f)
            close()
        }
        drawPath(path = path, color = color, style = stroke)
    }
}

@Composable
private fun SelectMultipleGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.10f
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Checkmark box
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.14f, size.height * 0.14f),
            size = Size(size.width * 0.72f, size.height * 0.72f),
            cornerRadius = CornerRadius(size.minDimension * 0.18f, size.minDimension * 0.18f),
            style = stroke
        )
        val check = Path().apply {
            moveTo(size.width * 0.32f, size.height * 0.52f)
            lineTo(size.width * 0.46f, size.height * 0.66f)
            lineTo(size.width * 0.70f, size.height * 0.38f)
        }
        drawPath(path = check, color = color, style = stroke)
    }
}

@Composable
private fun MediaTypeGlyph(
    isAudio: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.10f
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)

        if (isAudio) {
            // Musical note
            drawLine(
                color = color,
                start = Offset(size.width * 0.42f, size.height * 0.72f),
                end = Offset(size.width * 0.42f, size.height * 0.24f),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
            drawLine(
                color = color,
                start = Offset(size.width * 0.42f, size.height * 0.24f),
                end = Offset(size.width * 0.76f, size.height * 0.18f),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
            drawLine(
                color = color,
                start = Offset(size.width * 0.76f, size.height * 0.18f),
                end = Offset(size.width * 0.76f, size.height * 0.64f),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = color,
                radius = size.minDimension * 0.12f,
                center = Offset(size.width * 0.32f, size.height * 0.74f)
            )
            drawCircle(
                color = color,
                radius = size.minDimension * 0.12f,
                center = Offset(size.width * 0.66f, size.height * 0.66f)
            )
        } else {
            // Video frame with play triangle
            drawRoundRect(
                color = color,
                topLeft = Offset(size.width * 0.12f, size.height * 0.20f),
                size = Size(size.width * 0.76f, size.height * 0.60f),
                cornerRadius = CornerRadius(size.minDimension * 0.16f, size.minDimension * 0.16f),
                style = stroke
            )
            val play = Path().apply {
                moveTo(size.width * 0.43f, size.height * 0.37f)
                lineTo(size.width * 0.65f, size.height * 0.50f)
                lineTo(size.width * 0.43f, size.height * 0.63f)
                close()
            }
            drawPath(path = play, color = color)
        }
    }
}

@Composable
private fun MyFilesMoreDotsGlyph(color: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val cx = size.width / 2f
        val r = 1.6.dp.toPx()
        drawCircle(color, r, Offset(cx, size.height * 0.24f))
        drawCircle(color, r, Offset(cx, size.height * 0.50f))
        drawCircle(color, r, Offset(cx, size.height * 0.76f))
    }
}

@Preview(showBackground = true)
@Composable
fun MyFilesScreenPreview() {
    com.example.videodownloader.ui.theme.VideoDownloaderTheme {
        MyFilesScreen(
            initialSubTab = 0,
            onOpenUrlAndFetchFormats = {},
            onPlayLocalVideo = {}
        )
    }
}
