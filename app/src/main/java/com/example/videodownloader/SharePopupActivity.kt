@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.videodownloader

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import coil.compose.AsyncImage
import com.example.videodownloader.ui.theme.VideoDownloaderTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Floating dialog activity that:
 *  1. Receives a shared URL via ACTION_SEND.
 *  2. Extracts the clean URL from any surrounding text using regex.
 *  3. Calls youtubedl-android to fetch available formats (video + audio).
 *  4. Shows a Compose UI floating sheet with thumbnail, title, duration, and Video/Audio tabs.
 *  5. Enqueues a DownloadWorker when the user picks a format.
 *  6. Finishes immediately so the user returns to the source app.
 */
class SharePopupActivity : ComponentActivity() {

    companion object {
        private const val TAG = "SharePopupActivity"
        private val URL_REGEX = Regex(
            """(?:https?://|www\.)[^\s"']+""",
            RegexOption.IGNORE_CASE
        )
        const val WORK_NAME = "video_download"
    }

    private var videoInfoState by mutableStateOf<VideoInfo?>(null)
    private var isLoadingState by mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        SettingsRepository.ensureThemeLoaded(applicationContext)

        val sharedUrl = extractUrlFromIntent(intent)
        if (sharedUrl == null) {
            Toast.makeText(this, "No valid URL found in shared text", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val isYouTube = PresetFormats.isYouTubeUrl(sharedUrl)
        val isPlaylist = PresetFormats.isDedicatedPlaylistUrl(sharedUrl)
        val isVideoDownloadLink = ExternalLinkRouter.isVideoDownloadUrl(sharedUrl)

        if (!isPlaylist && !isVideoDownloadLink) {
            // Non-video web link shared from another app -> open cleanly in the In-App Browser!
            val browserIntent = Intent(this, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                data = android.net.Uri.parse(sharedUrl)
                putExtra("EXTRA_URL", sharedUrl)
                putExtra(ExternalLinkRouter.EXTRA_OPEN_IN_BROWSER, true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            startActivity(browserIntent)
            finish()
            return
        }

        if (isPlaylist) {
            // Playlist / Radio Mix -> Open main downloader app directly
            val mainIntent = Intent(this, MainActivity::class.java).apply {
                action = Intent.ACTION_SEND
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, sharedUrl)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            startActivity(mainIntent)
            finish()
            return
        }

        // Single Video -> Show floating popup with 4K to 144p options directly
        val initialInfo = PresetFormats.getPresetVideoInfo(sharedUrl)
        videoInfoState = initialInfo
        isLoadingState = false

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val parsed = YoutubeDLUtils.fetchVideoOrPlaylistInfo(applicationContext, sharedUrl)
                withContext(Dispatchers.Main) {
                    videoInfoState = parsed
                    if (!parsed.title.isNullOrBlank() && parsed.title != "YouTube Video" && !parsed.isPlaylist) {
                        TelemetryHelper.logSearchQuery(applicationContext, sharedUrl, parsed.title)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to fetch video details in popup", e)
            }
        }

        setContent {
            val currentThemeMode by SettingsRepository.themeModeFlow.collectAsState()
            VideoDownloaderTheme(themeMode = currentThemeMode) {
                DynamicAccentThemeWrapper {
                    val currentInfo = videoInfoState ?: initialInfo
                    SharePopupContent(
                        videoInfo = currentInfo,
                        isLoading = false,
                        onFormatSelected = { format -> startDownload(sharedUrl, format, isYouTube) },
                        onPlaylistDownloadSelected = { items, format, withSubs -> startPlaylistDownloads(items, format, withSubs) },
                        onDismiss = { finish() }
                    )
                }
            }
        }
    }

    private fun extractUrlFromIntent(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_SEND) return null
        if (intent.type != "text/plain") return null
        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return null
        return URL_REGEX.find(sharedText)?.value
    }

    private fun startDownload(url: String, format: MediaFormat, isYouTube: Boolean) {
        if (DownloadRepository.checkAndWarnDuplicate(applicationContext, url, format)) {
            return
        }
        val title = videoInfoState?.title ?: if (isYouTube) "YouTube Video" else "${PresetFormats.parseDomain(url)} Video"
        DownloadRepository.startDownload(applicationContext, url, title, format, durationSeconds = videoInfoState?.durationSeconds ?: 0L)
        Toast.makeText(this, "Added to download queue", Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun startPlaylistDownloads(selectedItems: List<PlaylistItem>, format: MediaFormat, downloadSubtitles: Boolean = false) {
        val (dups, toDownload) = selectedItems.partition { item ->
            DownloadRepository.findDuplicateDownload(item.url, format) != null
        }
        if (dups.isNotEmpty()) {
            val qualityLabel = format.resolution.ifBlank { format.extension.uppercase() }
            Toast.makeText(
                applicationContext,
                "Skipped ${dups.size} videos already downloaded in $qualityLabel quality. Queued ${toDownload.size} new items.",
                Toast.LENGTH_LONG
            ).show()
        }
        if (toDownload.isNotEmpty()) {
            DownloadRepository.startBatchDownloads(applicationContext, toDownload, format, downloadSubtitles)
            if (dups.isEmpty()) {
                Toast.makeText(this, "Added ${toDownload.size} items to download queue", Toast.LENGTH_SHORT).show()
            }
            finish()
        }
    }
}

// ── Data classes ───────────────────────────────────────────────────

data class PlaylistItem(
    val id: String,
    val title: String,
    val url: String,
    val thumbnailUrl: String,
    val durationSeconds: Long,
    val isSelected: Boolean = true
)

data class VideoInfo(
    val title: String,
    val thumbnailUrl: String,
    val durationSeconds: Long,
    val videoFormats: List<MediaFormat>,
    val audioFormats: List<MediaFormat>,
    val isPlaylist: Boolean = false,
    val isRadio: Boolean = false,
    val playlistItems: List<PlaylistItem> = emptyList()
)

data class MediaFormat(
    val formatId: String,
    val extension: String,
    val fileSizeBytes: Long,
    val resolution: String,
    val formatNote: String,
    val bitrate: Double,
    val hasVideo: Boolean,
    val hasAudio: Boolean,
    val isCombined: Boolean = false
)

// ── Shared Accent Tokens & Format Helpers ──────────────────────────

private val AccentCobalt = Color(0xFF1D4ED8)
private val AccentIndigo = Color(0xFF4F46E5)
private val AccentBrush = Brush.horizontalGradient(listOf(AccentCobalt, AccentIndigo))

private enum class FormatSortMode { QUALITY, SMALLEST }

private fun MediaFormat.primaryLabel(): String {
    return if (hasVideo) {
        resolution.ifBlank { formatNote.ifBlank { "Video" } }
    } else {
        formatNote.ifBlank {
            if (bitrate > 0) "${bitrate.toInt()} kbps" else extension.uppercase()
        }
    }
}

private fun MediaFormat.shortBadgeText(): String {
    val raw = primaryLabel().uppercase()
    return when {
        raw.contains("2160") || raw.contains("4K") -> "4K"
        raw.contains("1440") || raw.contains("2K") -> "2K"
        raw.contains("1080") -> "1080p"
        raw.contains("720") -> "720p"
        raw.contains("480") -> "480p"
        raw.contains("360") -> "360p"
        raw.contains("240") -> "240p"
        raw.contains("144") -> "144p"
        !hasVideo -> extension.uppercase().ifBlank { "AUD" }
        else -> raw.take(6)
    }
}

private fun MediaFormat.isHighDefinition(): Boolean {
    val upper = primaryLabel().uppercase()
    return upper.contains("2160") || upper.contains("4K") ||
            upper.contains("1440") || upper.contains("2K") ||
            upper.contains("1080") || upper.contains("720")
}

private fun pickRecommendedFormat(formats: List<MediaFormat>, isVideoTab: Boolean): MediaFormat? {
    if (formats.isEmpty()) return null
    if (!isVideoTab) {
        return formats.maxByOrNull { it.bitrate } ?: formats.first()
    }
    return formats.firstOrNull { it.resolution.contains("1080", ignoreCase = true) }
        ?: formats.firstOrNull { it.resolution.contains("720", ignoreCase = true) }
        ?: formats.first()
}

private fun sortFormats(formats: List<MediaFormat>, sortMode: FormatSortMode): List<MediaFormat> {
    return when (sortMode) {
        FormatSortMode.QUALITY -> formats
        FormatSortMode.SMALLEST -> formats.sortedWith(
            compareBy<MediaFormat> { if (it.fileSizeBytes > 0L) 0 else 1 }
                .thenBy { it.fileSizeBytes }
                .thenBy { it.bitrate }
        )
    }
}

// ── Compose UI ─────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharePopupContent(
    videoInfo: VideoInfo,
    isLoading: Boolean,
    onFormatSelected: (MediaFormat) -> Unit,
    onPlaylistDownloadSelected: (List<PlaylistItem>, MediaFormat, Boolean) -> Unit = { _, _, _ -> },
    onDismiss: () -> Unit
) {
    val palette = rememberAppAccentPalette()
    val haptic = LocalHapticFeedback.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var sortMode by remember { mutableStateOf(FormatSortMode.QUALITY) }

    val isPlaylistView = videoInfo.isPlaylist || videoInfo.isRadio || videoInfo.playlistItems.isNotEmpty()
    val showFetchingState = isLoading && videoInfo.playlistItems.isEmpty() &&
            (videoInfo.title == "YouTube Video" || videoInfo.title.endsWith("Video"))

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.48f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 16.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .wrapContentHeight()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            shadowElevation = 18.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Top Accent Hairline
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(palette.gradientBrush)
                )

                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    // Sheet Drag Handle
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(38.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Header Row: Thumbnail / App Title / Close Button
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (!isPlaylistView) {
                            MediaThumbnailBox(
                                thumbnailUrl = videoInfo.thumbnailUrl,
                                durationSeconds = videoInfo.durationSeconds,
                                width = 88.dp,
                                height = 52.dp,
                                cornerRadius = 10.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (showFetchingState) "Loading video details..." else videoInfo.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            val metaLine = buildString {
                                append("Video Downloader")
                                if (!isPlaylistView && !showFetchingState) {
                                    append(" · ${videoInfo.videoFormats.size} video")
                                    append(" · ${videoInfo.audioFormats.size} audio")
                                }
                            }
                            Text(
                                text = metaLine,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        // 40dp Circular Dismiss Icon Button
                        Surface(
                            onClick = onDismiss,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                PopupCloseIcon(
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    if (showFetchingState) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                .padding(vertical = 22.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(26.dp),
                                strokeWidth = 2.5.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Fetching available resolutions & streams...",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (isPlaylistView) {
                        PlaylistDetailsContent(
                            videoInfo = videoInfo,
                            onDownloadSelected = onPlaylistDownloadSelected,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 460.dp)
                        )
                    } else {
                        val rawFormats = if (selectedTab == 0) videoInfo.videoFormats else videoInfo.audioFormats
                        val formats = remember(rawFormats, sortMode) { sortFormats(rawFormats, sortMode) }
                        val recommended = remember(rawFormats, selectedTab) {
                            pickRecommendedFormat(rawFormats, selectedTab == 0)
                        }

                        // Segmented Video / Audio Switcher
                        MediaCategorySegmentedBar(
                            selectedTab = selectedTab,
                            videoCount = videoInfo.videoFormats.size,
                            audioCount = videoInfo.audioFormats.size,
                            onSelectTab = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedTab = it
                            }
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Quick 1-Tap Recommended Download Banner
                        if (recommended != null) {
                            QuickSaveBestButton(
                                format = recommended,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onFormatSelected(recommended)
                                }
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        // List Header + Sort Toggle
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (selectedTab == 0) "All video qualities" else "All audio tracks",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            FormatSortToggle(
                                sortMode = sortMode,
                                onToggle = {
                                    sortMode = if (sortMode == FormatSortMode.QUALITY) {
                                        FormatSortMode.SMALLEST
                                    } else {
                                        FormatSortMode.QUALITY
                                    }
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        if (formats.isEmpty()) {
                            EmptyFormatsCard(isVideo = selectedTab == 0)
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 336.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(formats) { format ->
                                    FormatRow(
                                        format = format,
                                        onSelect = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onFormatSelected(it)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Reusable playlist details & format selector.
 * Allows picking video or audio format and applying it across all items in the playlist/radio.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailsContent(
    videoInfo: VideoInfo,
    isLoadingRealtime: Boolean = false,
    listState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
    onDownloadSelected: (List<PlaylistItem>, MediaFormat, Boolean) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Video, 1 = Audio
    val formats = if (selectedTab == 0) videoInfo.videoFormats else videoInfo.audioFormats

    var selectedFormat by remember(selectedTab, videoInfo) {
        mutableStateOf(
            formats.firstOrNull()
                ?: videoInfo.videoFormats.firstOrNull()
                ?: videoInfo.audioFormats.first()
        )
    }

    var itemsState by remember(videoInfo.playlistItems.size) {
        mutableStateOf(videoInfo.playlistItems)
    }

    var downloadSubtitles by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }

    val filteredItems = remember(itemsState, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) itemsState
        else itemsState.filter { it.title.contains(q, ignoreCase = true) }
    }

    val selectedItemsList = remember(itemsState) { itemsState.filter { it.isSelected } }
    val selectedCount = selectedItemsList.size
    val allSelected = itemsState.isNotEmpty() && selectedCount == itemsState.size
    val totalSelectedDuration = remember(selectedItemsList) {
        selectedItemsList.sumOf { it.durationSeconds.coerceAtLeast(0L) }
    }
    val estimatedBatchSize = remember(selectedCount, selectedFormat) {
        if (selectedFormat.fileSizeBytes > 0L && selectedCount > 0) {
            selectedFormat.fileSizeBytes * selectedCount
        } else 0L
    }

    Column(modifier = modifier) {
        // ── Live Streaming Progress Banner ──
        AnimatedVisibility(
            visible = isLoadingRealtime || itemsState.isEmpty(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (itemsState.isEmpty()) {
                                "Connecting to playlist stream..."
                            } else {
                                "Streaming playlist tracks · ${itemsState.size} loaded"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(CircleShape),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                    )
                }
            }
        }

        // ── Playlist / Radio Header Card ──
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        PopupPlaylistIcon(
                            isRadio = videoInfo.isRadio,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = videoInfo.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val summaryText = buildString {
                        append(if (videoInfo.isRadio) "Radio Mix" else "Playlist")
                        append(" · $selectedCount/${itemsState.size} selected")
                        if (totalSelectedDuration > 0L) {
                            append(" · ${formatDuration(totalSelectedDuration)}")
                        }
                        if (estimatedBatchSize > 0L) {
                            append(" · ~${formatFileSize(estimatedBatchSize)}")
                        }
                    }
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Toggle Playlist Filter Search Button
                Surface(
                    onClick = {
                        showSearch = !showSearch
                        if (!showSearch) searchQuery = ""
                    },
                    shape = CircleShape,
                    color = if (showSearch) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    } else {
                        Color.Transparent
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        PopupSearchIcon(
                            tint = if (showSearch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }

        // ── Optional Live Filter Search Field ──
        AnimatedVisibility(
            visible = showSearch,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PopupSearchIcon(
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Filter ${itemsState.size} tracks by title...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable { searchQuery = "" }
                                .padding(start = 8.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // ── Compact Segmented Video/Audio + Quality Row ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                listOf("Video", "Audio").forEachIndexed { index, label ->
                    val isSelected = selectedTab == index
                    val bg by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        animationSpec = tween(160),
                        label = "playlistTabBg"
                    )
                    val fg by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(160),
                        label = "playlistTabFg"
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(bg)
                            .clickable {
                                selectedTab = index
                                val nextList = if (index == 0) videoInfo.videoFormats else videoInfo.audioFormats
                                nextList.firstOrNull()?.let { selectedFormat = it }
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = fg
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(formats) { format ->
                    val isSelected = format == selectedFormat
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedFormat = format
                        },
                        shape = RoundedCornerShape(9.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            }
                        )
                    ) {
                        Text(
                            text = format.primaryLabel(),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            fontSize = 11.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // ── Selection Toolbar: Select All, Invert, CC Subtitles ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            val newState = !allSelected
                            itemsState = itemsState.map { it.copy(isSelected = newState) }
                        }
                        .padding(vertical = 4.dp, horizontal = 2.dp)
                ) {
                    CompactCheckCircle(checked = allSelected)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (allSelected) "Deselect all" else "Select all",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (itemsState.size > 1) {
                    Text(
                        text = "Invert",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                itemsState = itemsState.map { it.copy(isSelected = !it.isSelected) }
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }

            // Clean CC Toggle Chip
            Surface(
                onClick = { downloadSubtitles = !downloadSubtitles },
                shape = RoundedCornerShape(8.dp),
                color = if (downloadSubtitles) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                },
                border = BorderStroke(
                    1.dp,
                    if (downloadSubtitles) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "CC",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (downloadSubtitles) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (downloadSubtitles) "Subtitles on" else "Subtitles",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (downloadSubtitles) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // ── Playlist Items LazyColumn with Draggable & Auto-Shrink Scrollbar ──
        if (filteredItems.isEmpty() && itemsState.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No playlist tracks match \"$searchQuery\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .draggableVerticalScrollbar(listState)
            ) {
                itemsIndexed(
                    items = filteredItems,
                    key = { index, item -> "${item.id}_$index" }
                ) { _, item ->
                    PlaylistItemRow(
                        item = item,
                        selectedFormatLabel = selectedFormat.resolution.ifEmpty { selectedFormat.extension.uppercase() },
                        onToggleSelect = {
                            itemsState = itemsState.map { current ->
                                if (current.id == item.id) current.copy(isSelected = !current.isSelected)
                                else current
                            }
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // ── Prominent Download Action Button ──
        Button(
            onClick = {
                val selectedItems = itemsState.filter { it.isSelected }
                if (selectedItems.isNotEmpty()) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onDownloadSelected(selectedItems, selectedFormat, downloadSubtitles)
                }
            },
            enabled = selectedCount > 0,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            PopupDownloadIcon(tint = Color.White, modifier = Modifier.size(17.dp))
            Spacer(modifier = Modifier.width(8.dp))
            val qualityText = selectedFormat.resolution.ifEmpty { selectedFormat.extension.uppercase() }
            val mediaNoun = if (selectedFormat.hasVideo) "Video" else "Audio"
            val plural = if (selectedCount == 1) "" else "s"
            Text(
                text = "Download $selectedCount $mediaNoun$plural · $qualityText",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PlaylistItemRow(
    item: PlaylistItem,
    selectedFormatLabel: String,
    onToggleSelect: () -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = if (item.isSelected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(150),
        label = "playlistRowBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (item.isSelected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        },
        animationSpec = tween(150),
        label = "playlistRowBorder"
    )

    Surface(
        onClick = onToggleSelect,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompactCheckCircle(checked = item.isSelected)

            Spacer(modifier = Modifier.width(10.dp))

            MediaThumbnailBox(
                thumbnailUrl = item.thumbnailUrl,
                durationSeconds = item.durationSeconds,
                width = 82.dp,
                height = 46.dp,
                cornerRadius = 8.dp
            )

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 16.sp
                )
                Spacer(modifier = Modifier.height(3.dp))
                val meta = buildString {
                    append(selectedFormatLabel)
                    if (item.durationSeconds > 0) {
                        append(" · ${formatDuration(item.durationSeconds)}")
                    }
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (item.isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (item.isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

fun Modifier.draggableVerticalScrollbar(
    state: androidx.compose.foundation.lazy.LazyListState,
    color: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Red,
    width: androidx.compose.ui.unit.Dp = 6.dp
): Modifier = composed {
    val coroutineScope = rememberCoroutineScope()
    var isDragging by remember { mutableStateOf(false) }
    val isScrolling = state.isScrollInProgress || isDragging

    val targetWidth = if (isScrolling) width else 2.5.dp
    val targetAlpha = if (isScrolling) 0.9f else 0.35f

    val animatedWidth by animateDpAsState(targetValue = targetWidth, label = "scrollbarWidth")
    val animatedAlpha by animateFloatAsState(targetValue = targetAlpha, label = "scrollbarAlpha")

    this
        .drawWithContent {
            drawContent()
            val visibleItemsInfo = state.layoutInfo.visibleItemsInfo
            val totalItemsCount = state.layoutInfo.totalItemsCount
            val firstVisibleIndex = visibleItemsInfo.firstOrNull()?.index ?: 0

            if (visibleItemsInfo.isNotEmpty() && totalItemsCount > visibleItemsInfo.size) {
                val trackX = this.size.width - animatedWidth.toPx()
                if (isScrolling) {
                    drawRoundRect(
                        color = color.copy(alpha = 0.14f),
                        topLeft = Offset(trackX, 0f),
                        size = Size(animatedWidth.toPx(), this.size.height),
                        cornerRadius = CornerRadius(animatedWidth.toPx() / 2f, animatedWidth.toPx() / 2f)
                    )
                }

                val elementHeight = this.size.height / totalItemsCount
                val rawHeight = (visibleItemsInfo.size * elementHeight).coerceAtLeast(32.dp.toPx())
                val maxOffset = (this.size.height - rawHeight).coerceAtLeast(0f)
                val scrollbarOffsetY = (firstVisibleIndex * elementHeight).coerceIn(0f, maxOffset)

                drawRoundRect(
                    color = color.copy(alpha = animatedAlpha),
                    topLeft = Offset(trackX, scrollbarOffsetY),
                    size = Size(animatedWidth.toPx(), rawHeight),
                    cornerRadius = CornerRadius(animatedWidth.toPx() / 2f, animatedWidth.toPx() / 2f)
                )
            }
        }
        .pointerInput(state) {
            detectVerticalDragGestures(
                onDragStart = { isDragging = true },
                onDragEnd = { isDragging = false },
                onDragCancel = { isDragging = false },
                onVerticalDrag = { change, dragAmount ->
                    change.consume()
                    val totalItems = state.layoutInfo.totalItemsCount
                    if (totalItems > 0 && this.size.height > 0) {
                        val deltaFraction = dragAmount / this.size.height
                        val deltaItems = (deltaFraction * totalItems).toInt()
                        val newIndex = (state.firstVisibleItemIndex + deltaItems).coerceIn(0, totalItems - 1)
                        coroutineScope.launch {
                            state.scrollToItem(newIndex)
                        }
                    }
                }
            )
        }
}

/**
 * Reusable video details & format selector.
 * Rendered inline in MainActivity, or wrapped in a floating Card in SharePopupActivity.
 */
@Composable
fun VideoDetailsContent(
    videoInfo: VideoInfo,
    onFormatSelected: (MediaFormat) -> Unit,
    onFormatSelectedWithSubs: ((MediaFormat, Boolean) -> Unit)? = null,
    onClear: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var downloadSubtitles by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf(FormatSortMode.QUALITY) }

    val dispatchSelection: (MediaFormat) -> Unit = { selected ->
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (onFormatSelectedWithSubs != null) {
            onFormatSelectedWithSubs(selected, downloadSubtitles)
        } else {
            onFormatSelected(selected)
        }
    }

    val rawFormats = if (selectedTab == 0) videoInfo.videoFormats else videoInfo.audioFormats
    val formats = remember(rawFormats, sortMode) { sortFormats(rawFormats, sortMode) }
    val recommended = remember(rawFormats, selectedTab) {
        pickRecommendedFormat(rawFormats, selectedTab == 0)
    }

    Column(modifier = modifier) {
        // ── Compact Media Summary Card (with integrated Clear button) ──
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MediaThumbnailBox(
                    thumbnailUrl = videoInfo.thumbnailUrl,
                    durationSeconds = videoInfo.durationSeconds,
                    width = 86.dp,
                    height = 48.dp,
                    cornerRadius = 8.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = videoInfo.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val detailMeta = buildString {
                        if (videoInfo.durationSeconds > 0) {
                            append(formatDuration(videoInfo.durationSeconds))
                            append(" · ")
                        }
                        append("${videoInfo.videoFormats.size} video · ${videoInfo.audioFormats.size} audio")
                    }
                    Text(
                        text = detailMeta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (onClear != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        onClick = onClear,
                        shape = RoundedCornerShape(9.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            PopupCloseIcon(
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(7.dp))

        // ── Unified Controls Row: Video/Audio Switcher + Inline CC Subtitles Toggle ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            MediaCategorySegmentedBar(
                selectedTab = selectedTab,
                videoCount = videoInfo.videoFormats.size,
                audioCount = videoInfo.audioFormats.size,
                onSelectTab = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    selectedTab = it
                },
                modifier = Modifier.weight(1f)
            )

            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    downloadSubtitles = !downloadSubtitles
                },
                shape = RoundedCornerShape(11.dp),
                color = if (downloadSubtitles) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (downloadSubtitles) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    }
                ),
                modifier = Modifier.height(38.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "CC",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (downloadSubtitles) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    CompactCheckCircle(checked = downloadSubtitles, sizeDp = 15)
                }
            }
        }

        Spacer(modifier = Modifier.height(7.dp))

        // ── Compact Single-Line Quick-Save Best Quality CTA ──
        if (recommended != null) {
            QuickSaveBestButton(
                format = recommended,
                onClick = { dispatchSelection(recommended) }
            )
            Spacer(modifier = Modifier.height(7.dp))
        }

        // ── Compact Formats List Header & Sort Toggle ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (selectedTab == 0) "Video streams" else "Audio streams",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FormatSortToggle(
                sortMode = sortMode,
                onToggle = {
                    sortMode = if (sortMode == FormatSortMode.QUALITY) {
                        FormatSortMode.SMALLEST
                    } else {
                        FormatSortMode.QUALITY
                    }
                }
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (formats.isEmpty()) {
            EmptyFormatsCard(isVideo = selectedTab == 0)
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                items(formats) { format ->
                    FormatRow(
                        format = format,
                        onSelect = dispatchSelection
                    )
                }
            }
        }
    }
}

@Composable
fun FormatRow(format: MediaFormat, onSelect: (MediaFormat) -> Unit) {
    val isHd = format.isHighDefinition()
    val qualityLabel = format.primaryLabel()
    val shortCode = format.shortBadgeText()

    Surface(
        onClick = { onSelect(format) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isHd) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Resolution / Codec Tile
            Box(
                modifier = Modifier
                    .width(48.dp)
                    .height(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (isHd) MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = shortCode,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isHd) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            // Middle Quality & Compact Metadata
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = qualityLabel,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 16.sp
                )
                val meta = buildString {
                    append(format.extension.uppercase())
                    if (format.fileSizeBytes > 0) {
                        append(" · ~${formatFileSize(format.fileSizeBytes)}")
                    }
                    if (!format.hasVideo && format.bitrate > 0) {
                        append(" · ${format.bitrate.toInt()} kbps")
                    } else if (format.hasVideo && format.hasAudio) {
                        append(" · Video + Audio")
                    } else if (format.hasVideo && !format.hasAudio) {
                        append(" · Auto-merge")
                    }
                }
                Text(
                    text = meta,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 14.sp
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Right Download Affordance
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.11f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PopupDownloadIcon(
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Save",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp
                    )
                }
            }
        }
    }
}

// ── Reusable Sub-Components & Crisp Vector Icons ───────────────────

@Composable
private fun MediaThumbnailBox(
    thumbnailUrl: String,
    durationSeconds: Long,
    width: Dp,
    height: Dp,
    cornerRadius: Dp
) {
    val palette = rememberAppAccentPalette()
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.linearGradient(
                    listOf(
                        palette.accent.copy(alpha = 0.25f),
                        palette.accentEnd.copy(alpha = 0.35f)
                    )
                )
            )
    ) {
        if (thumbnailUrl.isNotBlank()) {
            AsyncImage(
                model = thumbnailUrl,
                contentDescription = "Thumbnail",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
        // Subtle bottom scrim + duration overlay
        if (durationSeconds > 0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height * 0.45f)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                        )
                    )
            )
            Text(
                text = formatDuration(durationSeconds),
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(horizontal = 5.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun MediaCategorySegmentedBar(
    selectedTab: Int,
    videoCount: Int,
    audioCount: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        listOf(
            Triple(0, "Video", videoCount),
            Triple(1, "Audio", audioCount)
        ).forEach { (index, label, count) ->
            val isSelected = selectedTab == index
            val bg by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                animationSpec = tween(180),
                label = "segBg"
            )
            val textColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = tween(180),
                label = "segFg"
            )

            Surface(
                onClick = { onSelectTab(index) },
                modifier = Modifier
                    .weight(1f)
                    .height(32.dp),
                shape = RoundedCornerShape(8.dp),
                color = bg,
                shadowElevation = if (isSelected) 2.dp else 0.dp
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (index == 0) {
                        PopupVideoIcon(tint = textColor, modifier = Modifier.size(14.dp))
                    } else {
                        PopupAudioIcon(tint = textColor, modifier = Modifier.size(14.dp))
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (count > 0) "$label ($count)" else label,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickSaveBestButton(
    format: MediaFormat,
    onClick: () -> Unit
) {
    val palette = rememberAppAccentPalette()
    val label = format.primaryLabel()
    val sizeText = if (format.fileSizeBytes > 0L) " · ~${formatFileSize(format.fileSizeBytes)}" else ""
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.gradientBrush)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.22f),
                    modifier = Modifier.size(26.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        PopupDownloadIcon(tint = Color.White, modifier = Modifier.size(13.dp))
                    }
                }
                Text(
                    text = "Quick Download · $label",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "${format.extension.uppercase()}$sizeText",
                color = Color.White.copy(alpha = 0.90f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FormatSortToggle(
    sortMode: FormatSortMode,
    onToggle: () -> Unit
) {
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Text(
            text = if (sortMode == FormatSortMode.QUALITY) "Sort: Best quality" else "Sort: Smallest size",
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun EmptyFormatsCard(isVideo: Boolean) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = if (isVideo) "No video formats available for this link." else "No audio formats available for this link.",
            modifier = Modifier.padding(vertical = 22.dp, horizontal = 16.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CompactCheckCircle(checked: Boolean, sizeDp: Int = 20) {
    val palette = rememberAppAccentPalette()
    val bg by animateColorAsState(
        targetValue = if (checked) palette.accent else Color.Transparent,
        animationSpec = tween(140),
        label = "checkBg"
    )
    val border by animateColorAsState(
        targetValue = if (checked) palette.accent else MaterialTheme.colorScheme.outline,
        animationSpec = tween(140),
        label = "checkBorder"
    )
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.5.dp, border, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Canvas(modifier = Modifier.size((sizeDp * 0.55f).dp)) {
                val path = Path().apply {
                    moveTo(size.width * 0.16f, size.height * 0.52f)
                    lineTo(size.width * 0.42f, size.height * 0.78f)
                    lineTo(size.width * 0.86f, size.height * 0.24f)
                }
                drawPath(
                    path = path,
                    color = Color.White,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

@Composable
private fun PopupCloseIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = 2.dp.toPx()
        val pad = size.minDimension * 0.2f
        drawLine(tint, Offset(pad, pad), Offset(size.width - pad, size.height - pad), stroke, StrokeCap.Round)
        drawLine(tint, Offset(size.width - pad, pad), Offset(pad, size.height - pad), stroke, StrokeCap.Round)
    }
}

@Composable
private fun PopupDownloadIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = 1.9.dp.toPx()
        val cx = size.width / 2f
        drawLine(tint, Offset(cx, size.height * 0.14f), Offset(cx, size.height * 0.68f), stroke, StrokeCap.Round)
        val arrow = Path().apply {
            moveTo(size.width * 0.26f, size.height * 0.48f)
            lineTo(cx, size.height * 0.72f)
            lineTo(size.width * 0.74f, size.height * 0.48f)
        }
        drawPath(arrow, tint, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(tint, Offset(size.width * 0.18f, size.height * 0.88f), Offset(size.width * 0.82f, size.height * 0.88f), stroke, StrokeCap.Round)
    }
}

@Composable
private fun PopupVideoIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = 1.7.dp.toPx()
        drawRoundRect(
            color = tint,
            topLeft = Offset(size.width * 0.1f, size.height * 0.2f),
            size = Size(size.width * 0.8f, size.height * 0.6f),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
            style = Stroke(stroke)
        )
        val play = Path().apply {
            moveTo(size.width * 0.43f, size.height * 0.36f)
            lineTo(size.width * 0.64f, size.height * 0.5f)
            lineTo(size.width * 0.43f, size.height * 0.64f)
            close()
        }
        drawPath(play, color = tint)
    }
}

@Composable
private fun PopupAudioIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = 1.7.dp.toPx()
        val stemX = size.width * 0.52f
        drawLine(tint, Offset(stemX, size.height * 0.72f), Offset(stemX, size.height * 0.2f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(stemX, size.height * 0.2f), Offset(size.width * 0.82f, size.height * 0.28f), stroke, StrokeCap.Round)
        drawCircle(
            color = tint,
            radius = size.minDimension * 0.16f,
            center = Offset(size.width * 0.38f, size.height * 0.74f)
        )
    }
}

@Composable
private fun PopupPlaylistIcon(isRadio: Boolean, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = 1.8.dp.toPx()
        if (isRadio) {
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(tint, radius = size.minDimension * 0.12f, center = c)
            drawCircle(tint, radius = size.minDimension * 0.28f, center = c, style = Stroke(stroke))
            drawCircle(tint.copy(alpha = 0.55f), radius = size.minDimension * 0.44f, center = c, style = Stroke(stroke))
        } else {
            drawLine(tint, Offset(size.width * 0.14f, size.height * 0.28f), Offset(size.width * 0.86f, size.height * 0.28f), stroke, StrokeCap.Round)
            drawLine(tint, Offset(size.width * 0.14f, size.height * 0.52f), Offset(size.width * 0.86f, size.height * 0.52f), stroke, StrokeCap.Round)
            drawLine(tint, Offset(size.width * 0.14f, size.height * 0.76f), Offset(size.width * 0.56f, size.height * 0.76f), stroke, StrokeCap.Round)
        }
    }
}

@Composable
private fun PopupSearchIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = 1.8.dp.toPx()
        val r = size.minDimension * 0.3f
        val c = Offset(size.width * 0.43f, size.height * 0.43f)
        drawCircle(tint, radius = r, center = c, style = Stroke(stroke))
        drawLine(
            tint,
            Offset(c.x + r * 0.72f, c.y + r * 0.72f),
            Offset(size.width * 0.86f, size.height * 0.86f),
            stroke,
            StrokeCap.Round
        )
    }
}

// ── Helpers ────────────────────────────────────────────────────────

fun formatDuration(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s)
    else "%d:%02d".format(m, s)
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0) return "Unknown size"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> "%.2f GB".format(gb)
        mb >= 1.0 -> "%.1f MB".format(mb)
        else -> "%.0f KB".format(kb)
    }
}
