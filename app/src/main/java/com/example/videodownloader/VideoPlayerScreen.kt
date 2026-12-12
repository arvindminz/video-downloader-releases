@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.media3.common.util.UnstableApi::class
)

package com.example.videodownloader

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.MediaMetadataRetriever
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val BG_AUDIO_CHANNEL_ID = "video_downloader_bg_audio"
private const val BG_AUDIO_NOTIFICATION_ID = 4092

private enum class DoubleTapSeekSide {
    NONE, LEFT, RIGHT
}

/**
 * Cohesive cinema-grade Light & Dark gradient palette for VideoPlayerScreen,
 * harmonized with HomeScreen, MyFilesScreen, and MeScreen (Cool Slate + Sapphire Cobalt / Indigo).
 */
@Immutable
private data class PlayerScreenPalette(
    val canvas: Color,
    val canvasGradientTop: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceSubtle: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accentStart: Color,
    val accentEnd: Color,
    val accentCyan: Color,
    val playingCardStart: Color,
    val playingCardEnd: Color,
    val playingBorder: Color,
    val draggingCardStart: Color,
    val draggingCardEnd: Color,
    val draggingBorder: Color
)

private val LightPlayerPalette = PlayerScreenPalette(
    canvas = Color(0xFFF6F8FB),
    canvasGradientTop = Color(0xFFE8F0FE),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFFFFFFF),
    surfaceSubtle = Color(0xFFEEF2F7),
    border = Color(0xFFE2E8F0),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF64748B),
    accentStart = Color(0xFF1D4ED8),
    accentEnd = Color(0xFF4F46E5),
    accentCyan = Color(0xFF0EA5E9),
    playingCardStart = Color(0xFFEFF6FF),
    playingCardEnd = Color(0xFFEEF2FF),
    playingBorder = Color(0xFF93C5FD),
    draggingCardStart = Color(0xFFDBEAFE),
    draggingCardEnd = Color(0xFFE0E7FF),
    draggingBorder = Color(0xFF2563EB)
)

private val DarkPlayerPalette = PlayerScreenPalette(
    canvas = Color(0xFF0B1120),
    canvasGradientTop = Color(0xFF162040),
    surface = Color(0xFF131C31),
    surfaceElevated = Color(0xFF18233D),
    surfaceSubtle = Color(0xFF1C2842),
    border = Color(0xFF23314D),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFCBD5E1),
    textMuted = Color(0xFF94A3B8),
    accentStart = Color(0xFF2563EB),
    accentEnd = Color(0xFF6366F1),
    accentCyan = Color(0xFF38BDF8),
    playingCardStart = Color(0xFF172554),
    playingCardEnd = Color(0xFF1E1B4B),
    playingBorder = Color(0xFF3B82F6),
    draggingCardStart = Color(0xFF1E3A8A),
    draggingCardEnd = Color(0xFF312E81),
    draggingBorder = Color(0xFF60A5FA)
)

@Composable
private fun rememberPlayerPalette(): PlayerScreenPalette {
    val app = rememberAppAccentPalette()
    return remember(app) {
        PlayerScreenPalette(
            canvas = app.canvas,
            canvasGradientTop = if (app.isDark) app.accentContainer.copy(alpha = 0.72f) else app.accentContainer,
            surface = app.surface,
            surfaceElevated = if (app.isDark) Color(0xFF18233D) else app.surface,
            surfaceSubtle = app.surfaceSubtle,
            border = app.border,
            textPrimary = app.textPrimary,
            textSecondary = app.textSecondary,
            textMuted = app.textMuted,
            accentStart = app.accent,
            accentEnd = app.accentEnd,
            accentCyan = app.accentEnd,
            playingCardStart = app.accentContainer,
            playingCardEnd = app.accentContainer.copy(alpha = 0.85f),
            playingBorder = app.accentBorder,
            draggingCardStart = app.accent.copy(alpha = if (app.isDark) 0.28f else 0.16f),
            draggingCardEnd = app.accentEnd.copy(alpha = if (app.isDark) 0.34f else 0.20f),
            draggingBorder = app.accent
        )
    }
}

/**
 * Coordinates smooth, real-time drag-and-drop reordering inside a LazyColumn
 * using actual measured item bounds plus continuous viewport-edge auto-scrolling.
 */
private class PlaylistDragCoordinator(
    private val listState: LazyListState,
    private val headerItemCount: Int,
    private val onMove: (fromIndex: Int, toIndex: Int) -> Unit,
    private val onSwapHaptic: () -> Unit
) {
    var draggedItemId by mutableStateOf<String?>(null)
        private set

    var draggedItemOffsetY by mutableFloatStateOf(0f)
        private set

    var edgeScrollSpeedPx by mutableFloatStateOf(0f)
        private set

    fun startDrag(itemId: String) {
        draggedItemId = itemId
        draggedItemOffsetY = 0f
        edgeScrollSpeedPx = 0f
    }

    fun onDragDelta(deltaY: Float, edgeThresholdPx: Float) {
        val currentId = draggedItemId ?: return
        draggedItemOffsetY += deltaY

        val layoutInfo = listState.layoutInfo
        val visibleItems = layoutInfo.visibleItemsInfo
        val currentInfo = visibleItems.firstOrNull { it.key == currentId } ?: return

        val draggedStart = currentInfo.offset + draggedItemOffsetY
        val draggedEnd = draggedStart + currentInfo.size
        val draggedCenter = (draggedStart + draggedEnd) / 2f

        val targetInfo = visibleItems.firstOrNull { item ->
            item.index >= headerItemCount &&
                    item.key != currentId &&
                    draggedCenter >= item.offset &&
                    draggedCenter <= (item.offset + item.size)
        }

        if (targetInfo != null) {
            val fromPlaylistIdx = currentInfo.index - headerItemCount
            val toPlaylistIdx = targetInfo.index - headerItemCount
            if (fromPlaylistIdx >= 0 && toPlaylistIdx >= 0 && fromPlaylistIdx != toPlaylistIdx) {
                val offsetDelta = currentInfo.offset - targetInfo.offset
                onMove(fromPlaylistIdx, toPlaylistIdx)
                draggedItemOffsetY += offsetDelta
                onSwapHaptic()
            }
        }

        val viewportStart = layoutInfo.viewportStartOffset.toFloat()
        val viewportEnd = layoutInfo.viewportEndOffset.toFloat()
        val distFromTop = draggedStart - viewportStart
        val distFromBottom = viewportEnd - draggedEnd

        edgeScrollSpeedPx = when {
            distFromTop < edgeThresholdPx && deltaY <= 0f -> {
                val factor = (1f - (distFromTop / edgeThresholdPx).coerceIn(0f, 1f))
                -(10f + factor * 24f)
            }
            distFromBottom < edgeThresholdPx && deltaY >= 0f -> {
                val factor = (1f - (distFromBottom / edgeThresholdPx).coerceIn(0f, 1f))
                (10f + factor * 24f)
            }
            else -> 0f
        }
    }

    fun applyAutoScrollConsumed(scrolledPx: Float, edgeThresholdPx: Float) {
        if (draggedItemId != null && scrolledPx != 0f) {
            onDragDelta(deltaY = scrolledPx, edgeThresholdPx = edgeThresholdPx)
        }
    }

    fun endDrag() {
        draggedItemId = null
        draggedItemOffsetY = 0f
        edgeScrollSpeedPx = 0f
    }
}

/**
 * Shares the actual currently playing media file via Android FileProvider / Content URI
 * (or falls back to the online video URL if playing a remote TrendingVideo stream).
 */
private fun shareCurrentlyPlayingMedia(
    context: Context,
    activeItem: DownloadItem?,
    activePlayingPath: String?,
    activeVideo: TrendingVideo?,
    displayTitle: String
) {
    // 1. Prefer the app's existing DownloadItem file sharer when playing a downloaded file
    if (activeItem != null) {
        try {
            shareDownloadedFile(context, activeItem)
            return
        } catch (e: Exception) {
            Log.w("VideoPlayerScreen", "shareDownloadedFile fallback triggered", e)
        }
    }

    // 2. Direct content:// URI or local file path on storage
    if (!activePlayingPath.isNullOrBlank()) {
        try {
            val shareUri: Uri? = when {
                activePlayingPath.startsWith("content://") -> Uri.parse(activePlayingPath)
                activePlayingPath.startsWith("http://") || activePlayingPath.startsWith("https://") -> null
                else -> {
                    val file = File(activePlayingPath)
                    if (file.exists()) {
                        resolveFileProviderUri(context, file)
                    } else {
                        null
                    }
                }
            }

            if (shareUri != null) {
                val ext = activePlayingPath.substringAfterLast(".", "").lowercase(Locale.ROOT)
                val mimeType = context.contentResolver.getType(shareUri) ?: when (ext) {
                    "mp3", "m4a", "aac", "ogg", "wav", "opus", "flac" -> "audio/*"
                    "mp4", "mkv", "webm", "mov", "3gp", "avi" -> "video/*"
                    else -> "*/*"
                }
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = mimeType
                    putExtra(Intent.EXTRA_STREAM, shareUri)
                    putExtra(Intent.EXTRA_SUBJECT, displayTitle)
                    clipData = ClipData.newRawUri(displayTitle, shareUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Share $displayTitle"))
                return
            }
        } catch (e: Exception) {
            Log.w("VideoPlayerScreen", "Direct file share failed", e)
        }
    }

    // 3. Online stream URL fallback
    val shareLink = activeVideo?.videoUrl ?: activePlayingPath ?: displayTitle
    val textIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, displayTitle)
        putExtra(Intent.EXTRA_TEXT, shareLink)
    }
    context.startActivity(Intent.createChooser(textIntent, "Share Video"))
}

private fun resolveFileProviderUri(context: Context, file: File): Uri? {
    val authorities = listOf(
        "${context.packageName}.fileprovider",
        "${context.packageName}.provider"
    )
    for (authority in authorities) {
        try {
            return FileProvider.getUriForFile(context, authority, file)
        } catch (_: IllegalArgumentException) {
            // Try next configured FileProvider authority
        }
    }
    return null
}

private const val ACTION_AUDIO_PREV = "com.example.videodownloader.AUDIO_PREV"
private const val ACTION_AUDIO_TOGGLE_PLAY = "com.example.videodownloader.AUDIO_TOGGLE_PLAY"
private const val ACTION_AUDIO_NEXT = "com.example.videodownloader.AUDIO_NEXT"
private const val ACTION_AUDIO_CLOSE = "com.example.videodownloader.AUDIO_CLOSE"

private const val MEDIA_SESSION_ACTIONS: Long =
    PlaybackState.ACTION_PLAY or
            PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_SKIP_TO_PREVIOUS or
            PlaybackState.ACTION_SKIP_TO_NEXT or
            PlaybackState.ACTION_SEEK_TO or
            PlaybackState.ACTION_STOP

/**
 * Loads a software-backed Bitmap thumbnail for the media notification controller from
 * thumbnail URL, embedded audio cover art, or a local video frame, falling back to
 * a clean branded artwork tile so the notification always looks polished.
 */
private suspend fun loadNotificationThumbnailBitmap(
    context: Context,
    thumbnailUrl: String?,
    mediaPath: String?
): Bitmap = withContext(Dispatchers.IO) {
    // 1. Load remote or local thumbnail URL via Coil (software bitmap required for Notification IPC)
    if (!thumbnailUrl.isNullOrBlank()) {
        try {
            val loader = ImageLoader(context)
            val request = ImageRequest.Builder(context)
                .data(thumbnailUrl)
                .allowHardware(false)
                .size(512)
                .build()
            val result = loader.execute(request)
            val bmp = (result.drawable as? BitmapDrawable)?.bitmap
            if (bmp != null && !bmp.isRecycled) {
                return@withContext scaleNotificationBitmap(bmp)
            }
        } catch (e: Exception) {
            Log.w("VideoPlayerScreen", "Could not load thumbnail URL for notification", e)
        }
    }

    // 2. Extract embedded cover art or video frame from local file / content URI
    if (!mediaPath.isNullOrBlank() &&
        !mediaPath.startsWith("http://") &&
        !mediaPath.startsWith("https://")
    ) {
        val retriever = MediaMetadataRetriever()
        try {
            if (mediaPath.startsWith("content://")) {
                retriever.setDataSource(context, Uri.parse(mediaPath))
            } else {
                val file = File(mediaPath)
                if (file.exists()) {
                    retriever.setDataSource(file.absolutePath)
                }
            }
            val embedded = retriever.embeddedPicture
            if (embedded != null && embedded.isNotEmpty()) {
                val decoded = BitmapFactory.decodeByteArray(embedded, 0, embedded.size)
                if (decoded != null && !decoded.isRecycled) {
                    return@withContext scaleNotificationBitmap(decoded)
                }
            }
            val frame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
            if (frame != null && !frame.isRecycled) {
                return@withContext scaleNotificationBitmap(frame)
            }
        } catch (e: Exception) {
            Log.w("VideoPlayerScreen", "Could not extract local frame for notification thumbnail", e)
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    // 3. Clean branded gradient fallback artwork
    createDefaultAudioArtworkBitmap()
}

private fun scaleNotificationBitmap(source: Bitmap, maxDim: Int = 512): Bitmap {
    val width = source.width
    val height = source.height
    if (width <= 0 || height <= 0) return source
    val largest = maxOf(width, height)
    if (largest <= maxDim && source.config == Bitmap.Config.ARGB_8888) {
        return source
    }
    val scale = if (largest > maxDim) maxDim.toFloat() / largest.toFloat() else 1f
    val targetW = (width * scale).toInt().coerceAtLeast(1)
    val targetH = (height * scale).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(source, targetW, targetH, true)
}

private fun createDefaultAudioArtworkBitmap(): Bitmap {
    val size = 256
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f,
            0f,
            size.toFloat(),
            size.toFloat(),
            intArrayOf(0xFF1D4ED8.toInt(), 0xFF4F46E5.toInt(), 0xFF0F172A.toInt()),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bgPaint)

    val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x33FFFFFF
        style = Paint.Style.STROKE
        strokeWidth = 6f
    }
    canvas.drawCircle(size / 2f, size / 2f, size * 0.30f, ringPaint)

    val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 10f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    canvas.drawLine(size * 0.43f, size * 0.65f, size * 0.43f, size * 0.34f, notePaint)
    canvas.drawLine(size * 0.43f, size * 0.34f, size * 0.65f, size * 0.29f, notePaint)
    canvas.drawLine(size * 0.65f, size * 0.29f, size * 0.65f, size * 0.59f, notePaint)

    val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        style = Paint.Style.FILL
    }
    canvas.drawCircle(size * 0.37f, size * 0.66f, 15f, headPaint)
    canvas.drawCircle(size * 0.59f, size * 0.60f, 15f, headPaint)
    return bitmap
}

private fun syncMediaSessionMetadata(
    mediaSession: MediaSession?,
    title: String,
    subtitle: String,
    durationMs: Long,
    thumbnail: Bitmap?
) {
    val session = mediaSession ?: return
    val builder = MediaMetadata.Builder()
        .putString(MediaMetadata.METADATA_KEY_TITLE, title)
        .putString(MediaMetadata.METADATA_KEY_ARTIST, subtitle)
        .putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE, title)
        .putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, subtitle)
        .putLong(MediaMetadata.METADATA_KEY_DURATION, durationMs.coerceAtLeast(0L))

    if (thumbnail != null && !thumbnail.isRecycled) {
        builder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, thumbnail)
        builder.putBitmap(MediaMetadata.METADATA_KEY_ART, thumbnail)
    }
    session.setMetadata(builder.build())
}

private fun syncMediaSessionPlaybackState(
    mediaSession: MediaSession?,
    isPlaying: Boolean,
    positionMs: Long,
    playbackSpeed: Float
) {
    val session = mediaSession ?: return
    val state = if (isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
    val effectiveSpeed = if (isPlaying) playbackSpeed.coerceAtLeast(0.25f) else 0f
    val playbackState = PlaybackState.Builder()
        .setActions(MEDIA_SESSION_ACTIONS)
        .setState(state, positionMs.coerceAtLeast(0L), effectiveSpeed)
        .build()
    session.setPlaybackState(playbackState)
}

private fun buildMediaNotificationAction(
    context: Context,
    iconRes: Int,
    title: String,
    pendingIntent: PendingIntent
): Notification.Action {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        Notification.Action.Builder(
            Icon.createWithResource(context, iconRes),
            title,
            pendingIntent
        ).build()
    } else {
        @Suppress("DEPRECATION")
        Notification.Action.Builder(iconRes, title, pendingIntent).build()
    }
}

/**
 * Shows or cancels a native MediaStyle background audio controller notification with
 * artwork thumbnail, Previous / Play-Pause / Next / Close controls, and an interactive
 * seekable progress bar powered by MediaSession.
 */
private fun updateBackgroundAudioNotification(
    context: Context,
    title: String,
    isPlaying: Boolean,
    currentPosMs: Long = 0L,
    durationMs: Long = 0L,
    show: Boolean,
    subtitle: String = "Background Audio",
    thumbnail: Bitmap? = null,
    mediaSession: MediaSession? = null,
    playbackSpeed: Float = 1.0f
) {
    try {
        val manager = NotificationManagerCompat.from(context)
        if (!show) {
            mediaSession?.isActive = false
            manager.cancel(BG_AUDIO_NOTIFICATION_ID)
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val systemManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val channel = NotificationChannel(
                BG_AUDIO_CHANNEL_ID,
                "Background Audio Playback",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Active audio playback controls while playing in background"
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            systemManager?.createNotificationChannel(channel)
        }

        // Sync MediaSession metadata (thumbnail + duration) and seekable PlaybackState
        if (mediaSession != null) {
            mediaSession.isActive = true
            syncMediaSessionMetadata(
                mediaSession = mediaSession,
                title = title,
                subtitle = subtitle,
                durationMs = durationMs,
                thumbnail = thumbnail
            )
            syncMediaSessionPlaybackState(
                mediaSession = mediaSession,
                isPlaying = isPlaying,
                positionMs = currentPosMs,
                playbackSpeed = playbackSpeed
            )
        }

        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = if (launchIntent != null) {
            PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            null
        }

        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val prevIntent = PendingIntent.getBroadcast(context, 101, Intent(ACTION_AUDIO_PREV).setPackage(context.packageName), flags)
        val playIntent = PendingIntent.getBroadcast(context, 102, Intent(ACTION_AUDIO_TOGGLE_PLAY).setPackage(context.packageName), flags)
        val nextIntent = PendingIntent.getBroadcast(context, 103, Intent(ACTION_AUDIO_NEXT).setPackage(context.packageName), flags)
        val closeIntent = PendingIntent.getBroadcast(context, 104, Intent(ACTION_AUDIO_CLOSE).setPackage(context.packageName), flags)

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(context, BG_AUDIO_CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context)
        }

        val mediaStyle = Notification.MediaStyle()
            .setShowActionsInCompactView(0, 1, 2)
            .apply {
                if (mediaSession != null) {
                    setMediaSession(mediaSession.sessionToken)
                }
            }

        builder
            .setSmallIcon(R.drawable.play_button)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setSubText(if (isPlaying) "Playing in background" else "Paused")
            .setOngoing(isPlaying)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setColor(0xFF1D4ED8.toInt())
            .addAction(
                buildMediaNotificationAction(
                    context = context,
                    iconRes = android.R.drawable.ic_media_previous,
                    title = "Previous",
                    pendingIntent = prevIntent
                )
            )
            .addAction(
                buildMediaNotificationAction(
                    context = context,
                    iconRes = if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                    title = if (isPlaying) "Pause" else "Play",
                    pendingIntent = playIntent
                )
            )
            .addAction(
                buildMediaNotificationAction(
                    context = context,
                    iconRes = android.R.drawable.ic_media_next,
                    title = "Next",
                    pendingIntent = nextIntent
                )
            )
            .addAction(
                buildMediaNotificationAction(
                    context = context,
                    iconRes = android.R.drawable.ic_menu_close_clear_cancel,
                    title = "Close",
                    pendingIntent = closeIntent
                )
            )
            .setStyle(mediaStyle)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setColorized(true)
        }
        if (thumbnail != null && !thumbnail.isRecycled) {
            builder.setLargeIcon(thumbnail)
        }
        if (contentPendingIntent != null) {
            builder.setContentIntent(contentPendingIntent)
        }

        manager.notify(BG_AUDIO_NOTIFICATION_ID, builder.build())
    } catch (e: SecurityException) {
        Log.w("VideoPlayerScreen", "Notification permission not granted for background audio", e)
    } catch (e: Exception) {
        Log.w("VideoPlayerScreen", "Could not update background audio notification", e)
    }
}

@OptIn(UnstableApi::class, ExperimentalMaterial3Api::class)
@Composable
fun VideoPlayerScreen(
    video: TrendingVideo? = null,
    localFilePath: String? = null,
    videoTitle: String? = null,
    onBack: () -> Unit,
    onDownloadVideo: (String) -> Unit = {},
    isInPipMode: Boolean = false,
    onRequestPipPopup: ((videoWidth: Int, videoHeight: Int) -> Boolean)? = null,
    isInAppPopup: Boolean = false,
    onEnterInAppPopup: (() -> Unit)? = null,
    onExpandFromInAppPopup: () -> Unit = {},
    containerSize: IntSize = IntSize.Zero,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = context as? LifecycleOwner
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val palette = rememberPlayerPalette()
    val isPreview = LocalInspectionMode.current

    var activeVideo by remember(video) { mutableStateOf(video) }
    var activePlayingPath by remember(localFilePath) { mutableStateOf(localFilePath) }
    var streamUrl by remember { mutableStateOf<String?>(localFilePath) }
    var isExtractingStream by remember { mutableStateOf(localFilePath.isNullOrBlank() && activeVideo != null) }

    // Collect ONLY playable completed media (strictly exclude APK and non-media installers!)
    val allDownloads by DownloadRepository.downloadItems.collectAsState()
    val completedMediaDownloads = remember(allDownloads) {
        allDownloads
            .filter { item ->
                item.status == DownloadStatus.COMPLETED &&
                        !item.extension.equals("apk", ignoreCase = true) &&
                        !item.formatId.equals("apk", ignoreCase = true) &&
                        !(item.savedPath ?: "").endsWith(".apk", ignoreCase = true)
            }
            .sortedByDescending { it.timestamp }
    }

    var allPlaylistItems by remember { mutableStateOf<List<DownloadItem>>(completedMediaDownloads) }
    var playerMediaFilter by remember { mutableStateOf(MediaFilterType.ALL) }

    // Keep playlist items updated when new downloads finish without overwriting manual order
    LaunchedEffect(completedMediaDownloads) {
        val validIds = completedMediaDownloads.map { it.id }.toSet()
        val kept = allPlaylistItems.filter { it.id in validIds }
        val existingIds = kept.map { it.id }.toSet()
        val newItems = completedMediaDownloads.filter { it.id !in existingIds }
        allPlaylistItems = if (kept.isEmpty()) completedMediaDownloads else newItems + kept
    }

    val videoOnlyCount = remember(allPlaylistItems) {
        allPlaylistItems.count { !isAudioDownloadItem(it) }
    }
    val audioOnlyCount = remember(allPlaylistItems) {
        allPlaylistItems.count { isAudioDownloadItem(it) }
    }

    fun isWhatsAppMediaItem(item: DownloadItem): Boolean {
        val title = item.title.lowercase()
        val url = item.url.lowercase()
        val path = item.savedPath?.lowercase() ?: ""
        return title.contains("whatsapp") || url.contains("whatsapp") || path.contains("whatsapp")
    }

    val isCurrentPlayingWhatsApp = remember(activePlayingPath, activeVideo) {
        val path = activePlayingPath?.lowercase() ?: ""
        val vTitle = activeVideo?.title?.lowercase() ?: ""
        path.contains("whatsapp") || vTitle.contains("whatsapp")
    }

    val playlistItems = remember(allPlaylistItems, playerMediaFilter, isCurrentPlayingWhatsApp) {
        if (isCurrentPlayingWhatsApp) {
            // Strictly WhatsApp videos only!
            allPlaylistItems.filter { isWhatsAppMediaItem(it) }
        } else {
            // Strictly non-WhatsApp videos for normal playback!
            when (playerMediaFilter) {
                MediaFilterType.ALL -> allPlaylistItems.filter { !isWhatsAppMediaItem(it) }
                MediaFilterType.VIDEO -> allPlaylistItems.filter { !isAudioDownloadItem(it) && !isWhatsAppMediaItem(it) }
                MediaFilterType.AUDIO -> allPlaylistItems.filter { isAudioDownloadItem(it) && !isWhatsAppMediaItem(it) }
                MediaFilterType.WHATSAPP -> allPlaylistItems.filter { isWhatsAppMediaItem(it) }
            }
        }
    }

    // Overlay controls & playback states
    var showControls by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var isLooping by remember { mutableStateOf(false) }
    var isAudioMode by remember { mutableStateOf(false) }
    var currentSpeed by remember { mutableFloatStateOf(1.0f) }
    var currentResizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var isLandscape by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }

    // Video intrinsic dimensions (detects portrait Reels/Shorts for 70% screen height + popup ratio)
    var videoIntrinsicWidth by remember { mutableIntStateOf(16) }
    var videoIntrinsicHeight by remember { mutableIntStateOf(9) }
    val isPortraitVideo = remember(videoIntrinsicWidth, videoIntrinsicHeight) {
        videoIntrinsicWidth > 0 && videoIntrinsicHeight > 0 &&
                (videoIntrinsicWidth.toFloat() / videoIntrinsicHeight.toFloat()) < 0.92f
    }
    // Single stable MutableState (no remember keys!) so NestedScrollConnection & LaunchedEffect never capture a stale state when switching between portrait videos in the playlist!
    var isPortraitPlayerCollapsed by remember { mutableStateOf(false) }
    LaunchedEffect(activePlayingPath, activeVideo) {
        isPortraitPlayerCollapsed = false
    }

    // Animated Gestures Walkthrough Coach-Marks Overlay (auto-shows once on first launch, replayable anytime via '?' icon)
    var showGesturesGuide by remember {
        mutableStateOf(!isPreview && !SettingsRepository.hasSeenPlayerGestureGuide(context))
    }

    // Fullscreen Center-Locked Zoom State (always centered to prevent screen edge mismatch!)
    var videoZoomScale by remember { mutableFloatStateOf(1f) }
    var videoBoxSize by remember { mutableStateOf(IntSize.Zero) }

    // Double-Tap Seek Feedback State (Left -10s / Right +10s)
    var doubleTapSide by remember { mutableStateOf(DoubleTapSeekSide.NONE) }
    var doubleTapSecondsAccumulated by remember { mutableIntStateOf(0) }
    var doubleTapTriggerCount by remember { mutableIntStateOf(0) }

    // Live position tracking for seekbar
    var isPlaying by remember { mutableStateOf(true) }
    var currentPositionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isSeeking by remember { mutableStateOf(false) }
    var sliderPositionMs by remember { mutableFloatStateOf(0f) }

    val activeDownloadItem = remember(allPlaylistItems, activePlayingPath) {
        if (activePlayingPath.isNullOrBlank()) {
            null
        } else {
            allPlaylistItems.firstOrNull { (it.savedPath ?: it.savedUri) == activePlayingPath }
        }
    }

    val displayTitle = remember(activeVideo, videoTitle, activePlayingPath, activeDownloadItem) {
        activeDownloadItem?.title
            ?: activePlayingPath?.substringAfterLast("/")
            ?: videoTitle
            ?: activeVideo?.title
            ?: "Video Player"
    }

    val activePlaylistIndex = remember(playlistItems, activePlayingPath, displayTitle) {
        playlistItems.indexOfFirst {
            (it.savedPath ?: it.savedUri) == activePlayingPath ||
                    it.title.equals(displayTitle, ignoreCase = true)
        }
    }

    val notificationSubtitle = remember(activeVideo, activePlaylistIndex, playlistItems.size) {
        when {
            activeVideo != null && activeVideo!!.channelName.isNotBlank() -> activeVideo!!.channelName
            activePlaylistIndex >= 0 -> "Track ${activePlaylistIndex + 1} of ${playlistItems.size} · Background Audio"
            else -> "Background Audio"
        }
    }

    var notificationThumbnail by remember { mutableStateOf<Bitmap?>(null) }

    // Load notification artwork thumbnail whenever active track changes in Audio Mode
    LaunchedEffect(
        isPreview,
        isAudioMode,
        activeDownloadItem?.thumbnailUrl,
        activeVideo?.thumbnailUrl,
        activePlayingPath
    ) {
        if (!isPreview && isAudioMode) {
            notificationThumbnail = loadNotificationThumbnailBitmap(
                context = context,
                thumbnailUrl = activeDownloadItem?.thumbnailUrl ?: activeVideo?.thumbnailUrl,
                mediaPath = activePlayingPath
            )
        }
    }

    // Platform MediaSession powering interactive notification seekbar & lockscreen controls
    val bgAudioMediaSession = remember(context, isPreview) {
        if (!isPreview) {
            MediaSession(context, "VideoDownloaderAudioSession")
        } else {
            null
        }
    }

    // Auto-reset landscape zoom when leaving landscape or entering audio/PiP mode
    LaunchedEffect(isLandscape, isAudioMode, isInPipMode) {
        if (!isLandscape || isAudioMode || isInPipMode) {
            videoZoomScale = 1f
        }
    }

    // Auto-hide double-tap seek indicator after 850ms
    LaunchedEffect(doubleTapTriggerCount) {
        if (doubleTapTriggerCount > 0) {
            delay(850)
            doubleTapSide = DoubleTapSeekSide.NONE
            doubleTapSecondsAccumulated = 0
        }
    }

    // System Insets Controller for hiding/showing status bar in landscape mode
    val window = activity?.window
    val insetsController = remember(window) {
        if (window != null) {
            WindowCompat.getInsetsController(window, window.decorView)
        } else {
            null
        }
    }

    val appBackground = MaterialTheme.colorScheme.background
    val isAppDark = remember(appBackground) {
        (appBackground.red * 0.299f + appBackground.green * 0.587f + appBackground.blue * 0.114f) < 0.5f
    }

    LaunchedEffect(isLandscape) {
        insetsController?.let { controller ->
            if (isLandscape) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    DisposableEffect(insetsController, isAppDark) {
        insetsController?.isAppearanceLightStatusBars = false // Force white status bar icons over black video player
        onDispose {
            insetsController?.isAppearanceLightStatusBars = !isAppDark
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // ExoPlayer Instance configured with Media AudioAttributes & WakeMode for background audio
    val exoPlayer = remember(context, isPreview) {
        if (!isPreview) {
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build()

            ExoPlayer.Builder(context)
                .setAudioAttributes(audioAttributes, true)
                .setHandleAudioBecomingNoisy(true)
                .build()
                .apply {
                    playWhenReady = true
                    repeatMode = Player.REPEAT_MODE_OFF
                    setWakeMode(C.WAKE_MODE_LOCAL)
                }
        } else {
            null
        }
    }

    // Apply Audio-Only track selection & background audio attributes whenever Audio Mode toggles
    LaunchedEffect(isAudioMode, exoPlayer) {
        val player = exoPlayer ?: return@LaunchedEffect
        val updatedParams = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, isAudioMode)
            .build()
        player.trackSelectionParameters = updatedParams

        val audioAttrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(if (isAudioMode) C.AUDIO_CONTENT_TYPE_MUSIC else C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        player.setAudioAttributes(audioAttrs, true)
        player.setWakeMode(if (isAudioMode) C.WAKE_MODE_LOCAL else C.WAKE_MODE_NONE)

        if (!isAudioMode) {
            updateBackgroundAudioNotification(
                context = context,
                title = displayTitle,
                isPlaying = false,
                show = false,
                mediaSession = bgAudioMediaSession
            )
        } else {
            updateBackgroundAudioNotification(
                context = context,
                title = displayTitle,
                isPlaying = player.isPlaying,
                currentPosMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = player.duration.coerceAtLeast(0L),
                show = true,
                subtitle = notificationSubtitle,
                thumbnail = notificationThumbnail,
                mediaSession = bgAudioMediaSession,
                playbackSpeed = currentSpeed
            )
        }
    }

    // Keep background audio notification & MediaSession synced with track, artwork, duration, speed & play/pause state
    LaunchedEffect(
        isAudioMode,
        displayTitle,
        notificationSubtitle,
        notificationThumbnail,
        isPlaying,
        durationMs,
        currentSpeed
    ) {
        if (!isPreview && isAudioMode) {
            updateBackgroundAudioNotification(
                context = context,
                title = displayTitle,
                isPlaying = isPlaying,
                currentPosMs = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: currentPositionMs,
                durationMs = durationMs,
                show = true,
                subtitle = notificationSubtitle,
                thumbnail = notificationThumbnail,
                mediaSession = bgAudioMediaSession,
                playbackSpeed = currentSpeed
            )
        }
    }

    // Lifecycle awareness: Pause video in background ONLY when Audio Mode is OFF;
    // when Audio Mode is ON, keep audio playing seamlessly in the background!
    val latestAudioMode by rememberUpdatedState(isAudioMode)
    val latestDisplayTitle by rememberUpdatedState(displayTitle)
    val latestNotificationSubtitle by rememberUpdatedState(notificationSubtitle)
    val latestNotificationThumbnail by rememberUpdatedState(notificationThumbnail)
    val latestCurrentSpeed by rememberUpdatedState(currentSpeed)
    val latestIsInPipMode by rememberUpdatedState(isInPipMode)
    DisposableEffect(lifecycleOwner, exoPlayer, isPreview) {
        if (lifecycleOwner != null && exoPlayer != null && !isPreview) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_STOP -> {
                        if (latestAudioMode) {
                            updateBackgroundAudioNotification(
                                context = context,
                                title = latestDisplayTitle,
                                isPlaying = exoPlayer.isPlaying,
                                currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                                durationMs = exoPlayer.duration.coerceAtLeast(0L),
                                show = true,
                                subtitle = latestNotificationSubtitle,
                                thumbnail = latestNotificationThumbnail,
                                mediaSession = bgAudioMediaSession,
                                playbackSpeed = latestCurrentSpeed
                            )
                        } else if (!latestIsInPipMode && activity?.isInPictureInPictureMode != true) {
                            exoPlayer.pause()
                        }
                    }
                    Lifecycle.Event.ON_START -> {
                        if (latestAudioMode) {
                            updateBackgroundAudioNotification(
                                context = context,
                                title = latestDisplayTitle,
                                isPlaying = exoPlayer.isPlaying,
                                currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                                durationMs = exoPlayer.duration.coerceAtLeast(0L),
                                show = true,
                                subtitle = latestNotificationSubtitle,
                                thumbnail = latestNotificationThumbnail,
                                mediaSession = bgAudioMediaSession,
                                playbackSpeed = latestCurrentSpeed
                            )
                        }
                    }
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        } else {
            onDispose {}
        }
    }

    fun playPlaylistItem(item: DownloadItem) {
        activeVideo = null
        val targetPath = item.savedPath ?: item.savedUri
        activePlayingPath = targetPath
        isExtractingStream = false

        if (!targetPath.isNullOrBlank() && exoPlayer != null) {
            val uri = if (targetPath.startsWith("content://") || targetPath.startsWith("http")) {
                Uri.parse(targetPath)
            } else {
                Uri.fromFile(File(targetPath))
            }
            exoPlayer.setMediaItem(MediaItem.fromUri(uri))
            exoPlayer.prepare()
            exoPlayer.play()
        }
    }

    fun playAdjacentItem(offset: Int) {
        if (playlistItems.isEmpty() || activePlaylistIndex == -1) return
        val nextIndex = activePlaylistIndex + offset
        if (nextIndex in playlistItems.indices) {
            playPlaylistItem(playlistItems[nextIndex])
        }
    }

    val latestNotificationPrevAction by rememberUpdatedState {
        if (activePlaylistIndex > 0) {
            playAdjacentItem(-1)
        } else if (exoPlayer != null) {
            exoPlayer.seekTo(0L)
            currentPositionMs = 0L
            syncMediaSessionPlaybackState(
                mediaSession = bgAudioMediaSession,
                isPlaying = exoPlayer.isPlaying,
                positionMs = 0L,
                playbackSpeed = currentSpeed
            )
        }
    }
    val latestNotificationNextAction by rememberUpdatedState {
        if (activePlaylistIndex >= 0 && activePlaylistIndex < playlistItems.lastIndex) {
            playAdjacentItem(1)
        } else if (playlistItems.isNotEmpty() && activePlaylistIndex == playlistItems.lastIndex) {
            playPlaylistItem(playlistItems.first())
        }
    }

    // Wire MediaSession.Callback (for interactive notification seekbar & system media controls)
    // and sync MediaSession PlaybackState whenever ExoPlayer seeks or changes speed
    DisposableEffect(bgAudioMediaSession, exoPlayer, isPreview) {
        if (!isPreview && bgAudioMediaSession != null && exoPlayer != null) {
            bgAudioMediaSession.setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    exoPlayer.play()
                }

                override fun onPause() {
                    exoPlayer.pause()
                }

                override fun onSkipToPrevious() {
                    latestNotificationPrevAction()
                }

                override fun onSkipToNext() {
                    latestNotificationNextAction()
                }

                override fun onSeekTo(pos: Long) {
                    val maxDur = exoPlayer.duration.coerceAtLeast(0L)
                    val targetPos = if (maxDur > 0L) pos.coerceIn(0L, maxDur) else pos.coerceAtLeast(0L)
                    exoPlayer.seekTo(targetPos)
                    currentPositionMs = targetPos
                    syncMediaSessionPlaybackState(
                        mediaSession = bgAudioMediaSession,
                        isPlaying = exoPlayer.isPlaying,
                        positionMs = targetPos,
                        playbackSpeed = latestCurrentSpeed
                    )
                }

                override fun onStop() {
                    exoPlayer.pause()
                    isAudioMode = false
                    updateBackgroundAudioNotification(
                        context = context,
                        title = latestDisplayTitle,
                        isPlaying = false,
                        show = false,
                        mediaSession = bgAudioMediaSession
                    )
                }
            })

            val mediaSessionSyncListener = object : Player.Listener {
                override fun onPositionDiscontinuity(
                    oldPosition: Player.PositionInfo,
                    newPosition: Player.PositionInfo,
                    reason: Int
                ) {
                    if (latestAudioMode) {
                        syncMediaSessionPlaybackState(
                            mediaSession = bgAudioMediaSession,
                            isPlaying = exoPlayer.isPlaying,
                            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                            playbackSpeed = exoPlayer.playbackParameters.speed
                        )
                    }
                }

                override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                    if (latestAudioMode) {
                        syncMediaSessionPlaybackState(
                            mediaSession = bgAudioMediaSession,
                            isPlaying = exoPlayer.isPlaying,
                            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                            playbackSpeed = playbackParameters.speed
                        )
                    }
                }
            }
            exoPlayer.addListener(mediaSessionSyncListener)

            onDispose {
                exoPlayer.removeListener(mediaSessionSyncListener)
                bgAudioMediaSession.setCallback(null)
                bgAudioMediaSession.isActive = false
                bgAudioMediaSession.release()
            }
        } else {
            onDispose {}
        }
    }

    // BroadcastReceiver for Background Audio Notification Actions (Previous, Play/Pause, Next, Close)
    DisposableEffect(context, exoPlayer) {
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    ACTION_AUDIO_PREV -> latestNotificationPrevAction()
                    ACTION_AUDIO_TOGGLE_PLAY -> {
                        val player = exoPlayer ?: return
                        if (player.isPlaying) player.pause() else player.play()
                    }
                    ACTION_AUDIO_NEXT -> latestNotificationNextAction()
                    ACTION_AUDIO_CLOSE -> {
                        isAudioMode = false
                        updateBackgroundAudioNotification(
                            context = context,
                            title = latestDisplayTitle,
                            isPlaying = false,
                            show = false,
                            mediaSession = bgAudioMediaSession
                        )
                    }
                }
            }
        }
        val filter = android.content.IntentFilter().apply {
            addAction(ACTION_AUDIO_PREV)
            addAction(ACTION_AUDIO_TOGGLE_PLAY)
            addAction(ACTION_AUDIO_NEXT)
            addAction(ACTION_AUDIO_CLOSE)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }
        onDispose {
            try { context.unregisterReceiver(receiver) } catch (_: Exception) {}
        }
    }

    fun movePlaylistItem(fromIndex: Int, toIndex: Int) {
        if (fromIndex in playlistItems.indices && toIndex in playlistItems.indices && fromIndex != toIndex) {
            val movedItem = playlistItems[fromIndex]
            val targetItem = playlistItems[toIndex]
            val mutable = allPlaylistItems.toMutableList()
            val realFrom = mutable.indexOfFirst { it.id == movedItem.id }
            val realTo = mutable.indexOfFirst { it.id == targetItem.id }
            if (realFrom in mutable.indices && realTo in mutable.indices && realFrom != realTo) {
                val removed = mutable.removeAt(realFrom)
                mutable.add(realTo, removed)
                allPlaylistItems = mutable
            }
        }
    }

    fun enterFullscreenLandscape() {
        if (!isLandscape && !isAudioMode) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            isLandscape = true
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }

    fun exitFullscreenToPortrait() {
        if (isLandscape) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            videoZoomScale = 1f
            isLandscape = false
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }

    fun enterPopupPipPlayer() {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        showControls = false
        showGesturesGuide = false
        if (isLandscape) {
            videoZoomScale = 1f
            isLandscape = false
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        // Enter In-App Mini Player so the user can freely interact with all other features of the app simultaneously!
        if (onEnterInAppPopup != null) {
            onEnterInAppPopup.invoke()
        } else {
            onRequestPipPopup?.invoke(videoIntrinsicWidth, videoIntrinsicHeight)
        }
    }

    fun seekByDelta(deltaMs: Long, side: DoubleTapSeekSide) {
        val player = exoPlayer
        if (player != null) {
            val currentPos = player.currentPosition.coerceAtLeast(0L)
            val maxDur = player.duration.coerceAtLeast(0L)
            val nextPos = if (maxDur > 0L) {
                (currentPos + deltaMs).coerceIn(0L, maxDur)
            } else {
                (currentPos + deltaMs).coerceAtLeast(0L)
            }
            player.seekTo(nextPos)
            currentPositionMs = nextPos
        }

        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (doubleTapSide == side) {
            doubleTapSecondsAccumulated += 10
        } else {
            doubleTapSide = side
            doubleTapSecondsAccumulated = 10
        }
        doubleTapTriggerCount += 1
    }

    fun toggleAudioMode() {
        val nextMode = !isAudioMode
        isAudioMode = nextMode
        if (nextMode && isLandscape) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            isLandscape = false
        }
        Toast.makeText(
            context,
            if (nextMode) "Audio mode enabled · Plays in background" else "Switched back to video mode",
            Toast.LENGTH_SHORT
        ).show()
    }

    val latestPlaylistItems by rememberUpdatedState(playlistItems)
    val latestActivePath by rememberUpdatedState(activePlayingPath)

    // Player state listener & Auto-Play Next in playlist
    DisposableEffect(exoPlayer, isPreview) {
        if (!isPreview && exoPlayer != null) {
            val listener = object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }

                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    if (videoSize.width > 0 && videoSize.height > 0) {
                        videoIntrinsicWidth = videoSize.width
                        videoIntrinsicHeight = videoSize.height
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) {
                        durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    } else if (playbackState == Player.STATE_ENDED) {
                        val items = latestPlaylistItems
                        val currentIndex = items.indexOfFirst {
                            (it.savedPath ?: it.savedUri) == latestActivePath
                        }
                        if (currentIndex != -1 && currentIndex + 1 < items.size) {
                            val nextItem = items[currentIndex + 1]
                            playPlaylistItem(nextItem)
                            Toast.makeText(context, "Playing next: ${nextItem.title}", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            exoPlayer.addListener(listener)
            onDispose {
                if (!latestAudioMode) {
                    updateBackgroundAudioNotification(context, latestDisplayTitle, isPlaying = false, show = false)
                    exoPlayer.removeListener(listener)
                    exoPlayer.release()
                } else {
                    updateBackgroundAudioNotification(
                        context = context,
                        title = latestDisplayTitle,
                        isPlaying = exoPlayer.isPlaying,
                        currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                        durationMs = exoPlayer.duration.coerceAtLeast(0L),
                        show = true,
                        subtitle = latestNotificationSubtitle,
                        thumbnail = latestNotificationThumbnail,
                        mediaSession = bgAudioMediaSession,
                        playbackSpeed = latestCurrentSpeed
                    )
                }
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        } else {
            onDispose {}
        }
    }

    // Auto-hide controls timer (3.5 seconds of inactivity in video mode)
    LaunchedEffect(showControls, isPlaying, isLocked, showSpeedMenu, isSeeking, isAudioMode) {
        if (showControls && isPlaying && !isLocked && !showSpeedMenu && !isSeeking && !isAudioMode) {
            delay(3500)
            showControls = false
        }
    }

    // Periodically update currentPositionMs for seekbar (MediaSession animates notification progress smoothly)
    LaunchedEffect(exoPlayer, isPreview, isAudioMode) {
        if (!isPreview && exoPlayer != null) {
            while (true) {
                if (!isSeeking) {
                    currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                    if (exoPlayer.duration > 0) {
                        durationMs = exoPlayer.duration
                    }
                }
                delay(350)
            }
        }
    }

    // Back Handler: Disabled while minimized in In-App Floating Popup so user navigates the rest of the app freely!
    BackHandler(enabled = !isInAppPopup) {
        when {
            showGesturesGuide -> {
                showGesturesGuide = false
                SettingsRepository.setPlayerGestureGuideSeen(context, true)
            }
            isLandscape -> {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                isLandscape = false
            }
            else -> onBack()
        }
    }

    // If local file path provided, play immediately
    LaunchedEffect(localFilePath, isPreview) {
        if (!isPreview && !localFilePath.isNullOrBlank() && exoPlayer != null) {
            isExtractingStream = false
            activePlayingPath = localFilePath
            val uri = if (localFilePath.startsWith("content://") || localFilePath.startsWith("http")) {
                Uri.parse(localFilePath)
            } else {
                Uri.fromFile(File(localFilePath))
            }
            exoPlayer.setMediaItem(MediaItem.fromUri(uri))
            exoPlayer.prepare()
            exoPlayer.play()
        }
    }

    // Extract direct stream URL for online video using yt-dlp
    LaunchedEffect(activeVideo, isPreview) {
        if (!isPreview && localFilePath.isNullOrBlank() && activeVideo != null && exoPlayer != null) {
            isExtractingStream = true
            streamUrl = null
            withContext(Dispatchers.IO) {
                try {
                    val request = com.yausername.youtubedl_android.YoutubeDLRequest(activeVideo!!.videoUrl).apply {
                        addOption("--dump-json")
                        addOption("--format", "best[ext=mp4]/best")
                        addOption("--no-warnings")
                        addOption("--socket-timeout", "6")
                        addOption("--extractor-args", "youtube:player_client=android,mweb,web")
                    }
                    val response = YoutubeDLUtils.execute(context, request)
                    val firstLine = response.out.lineSequence().firstOrNull { it.contains("{") }
                    if (firstLine != null) {
                        val json = org.json.JSONObject(firstLine)
                        val directUrl = json.optString("url", "").ifBlank {
                            val formatsArr = json.optJSONArray("formats")
                            if (formatsArr != null && formatsArr.length() > 0) {
                                formatsArr.getJSONObject(formatsArr.length() - 1).optString("url", "")
                            } else {
                                ""
                            }
                        }
                        if (directUrl.isNotBlank()) {
                            withContext(Dispatchers.Main) {
                                streamUrl = directUrl
                                isExtractingStream = false
                                exoPlayer.setMediaItem(MediaItem.fromUri(directUrl))
                                exoPlayer.prepare()
                                exoPlayer.play()
                            }
                        } else {
                            withContext(Dispatchers.Main) { isExtractingStream = false }
                        }
                    } else {
                        withContext(Dispatchers.Main) { isExtractingStream = false }
                    }
                } catch (e: Exception) {
                    Log.w("VideoPlayerScreen", "Failed to extract playback stream URL", e)
                    withContext(Dispatchers.Main) { isExtractingStream = false }
                }
            }
        }
    }

    val primaryGradient = remember(palette) {
        Brush.horizontalGradient(
            colors = listOf(palette.accentStart, palette.accentEnd)
        )
    }

    val sliderActiveGradient = remember(palette) {
        Brush.horizontalGradient(
            colors = listOf(palette.accentStart, palette.accentEnd, palette.accentCyan)
        )
    }

    val animatedZoomScale by animateFloatAsState(
        targetValue = if (isLandscape && !isAudioMode && !isInPipMode) videoZoomScale else 1f,
        label = "landscapeVideoZoom"
    )

    // Dynamic height for portrait videos: 70% of screen initially, shrinks smoothly to normal 16:9 when scrolling down, expands back to 70% when scrolling up!
    val normal16By9Height = (configuration.screenWidthDp.dp * 9f / 16f).coerceAtLeast(200.dp)
    val portraitExpandedHeight = (configuration.screenHeightDp.dp * 0.68f).coerceAtLeast(normal16By9Height)
    val targetPortraitPlayerHeight = when {
        isAudioMode -> normal16By9Height
        isPortraitVideo && !isPortraitPlayerCollapsed -> portraitExpandedHeight
        else -> normal16By9Height
    }
    val animatedPortraitPlayerHeight by animateDpAsState(
        targetValue = targetPortraitPlayerHeight,
        animationSpec = tween(durationMillis = 260),
        label = "portraitVideoHeight"
    )

    // ── IN-APP FLOATING POPUP MODE (Zero-interruption ExoPlayer; user interacts freely with entire app!) ──
    if (isInAppPopup) {
        InAppFloatingVideoPopup(
            exoPlayer = exoPlayer,
            isPreview = isPreview,
            isPlaying = isPlaying,
            isPortraitVideo = isPortraitVideo,
            isAudioMode = isAudioMode,
            displayTitle = displayTitle,
            currentPositionMs = currentPositionMs,
            durationMs = durationMs,
            hasPrevious = activePlaylistIndex > 0,
            hasNext = activePlaylistIndex != -1 && activePlaylistIndex + 1 < playlistItems.size,
            containerSize = containerSize,
            palette = palette,
            onTogglePlayPause = {
                if (exoPlayer?.isPlaying == true) exoPlayer.pause() else exoPlayer?.play()
            },
            onPrevious = {
                if (activePlaylistIndex > 0) {
                    playPlaylistItem(playlistItems[activePlaylistIndex - 1])
                }
            },
            onNext = {
                if (activePlaylistIndex != -1 && activePlaylistIndex + 1 < playlistItems.size) {
                    playPlaylistItem(playlistItems[activePlaylistIndex + 1])
                }
            },
            onExpand = { onExpandFromInAppPopup() },
            onClose = { onBack() },
            modifier = modifier
        )
        return
    }

    val latestIsPortraitVideo by rememberUpdatedState(isPortraitVideo)
    val latestIsLandscape by rememberUpdatedState(isLandscape)
    val latestIsAudioMode by rememberUpdatedState(isAudioMode)

    val portraitScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (latestIsPortraitVideo && !latestIsLandscape && !latestIsAudioMode) {
                    // User drags finger UP (scrolling list downward) -> shrink player to normal 16:9 ratio
                    if (available.y < -10f && !isPortraitPlayerCollapsed) {
                        isPortraitPlayerCollapsed = true
                    }
                    // User drags finger DOWN (scrolling list upward) -> expand player back to 70% screen
                    if (available.y > 14f && isPortraitPlayerCollapsed) {
                        isPortraitPlayerCollapsed = false
                    }
                }
                return Offset.Zero
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .then(if (!isLandscape && !isInPipMode) Modifier.statusBarsPadding() else Modifier)
                .nestedScroll(portraitScrollConnection)
        ) {
            // ── 1. VIDEO / AUDIO CANVAS WITH SWIPE FULLSCREEN/PIP, CENTER-LOCKED ZOOM & DOUBLE-TAP SEEK ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isLandscape || isInPipMode) {
                            Modifier.fillMaxHeight()
                        } else {
                            Modifier.height(animatedPortraitPlayerHeight)
                        }
                    )
                    .clip(RoundedCornerShape(0.dp))
                    .background(Color.Black)
                    .onSizeChanged { videoBoxSize = it }
                    // Layer 1: Single-Tap to toggle controls + Double-Tap Left/Right to seek -10s / +10s
                    .pointerInput(isLocked, isAudioMode, isInPipMode) {
                        if (!isInPipMode) {
                            detectTapGestures(
                                onTap = {
                                    if (!isLocked && !isAudioMode) {
                                        showControls = !showControls
                                    }
                                },
                                onDoubleTap = { tapOffset ->
                                    if (!isLocked) {
                                        val width = size.width.toFloat().coerceAtLeast(1f)
                                        when {
                                            tapOffset.x < width * 0.42f -> {
                                                seekByDelta(-10_000L, DoubleTapSeekSide.LEFT)
                                            }
                                            tapOffset.x > width * 0.58f -> {
                                                seekByDelta(10_000L, DoubleTapSeekSide.RIGHT)
                                            }
                                            else -> {
                                                if (exoPlayer?.isPlaying == true) exoPlayer.pause() else exoPlayer?.play()
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }
                    // Layer 2: Vertical Swipe Gestures (Swipe Up -> Fullscreen; Swipe Down in Fullscreen -> Portrait; Swipe Down in Portrait -> YouTube-style Popup PiP!)
                    .pointerInput(isLocked, isLandscape, isAudioMode, isInPipMode) {
                        if (!isLocked && !isAudioMode && !isInPipMode) {
                            var totalVerticalDrag = 0f
                            var gestureHandled = false
                            val swipeUpThreshold = with(density) { 64.dp.toPx() }
                            val swipeDownThreshold = with(density) { 74.dp.toPx() }
                            detectVerticalDragGestures(
                                onDragStart = {
                                    totalVerticalDrag = 0f
                                    gestureHandled = false
                                },
                                onVerticalDrag = { _, dragAmount ->
                                    if (gestureHandled || (isLandscape && videoZoomScale > 1.05f)) return@detectVerticalDragGestures
                                    totalVerticalDrag += dragAmount
                                    if (!isLandscape && totalVerticalDrag <= -swipeUpThreshold) {
                                        gestureHandled = true
                                        enterFullscreenLandscape()
                                    } else if (isLandscape && totalVerticalDrag >= swipeDownThreshold) {
                                        gestureHandled = true
                                        exitFullscreenToPortrait()
                                    } else if (!isLandscape && totalVerticalDrag >= swipeDownThreshold * 1.25f) {
                                        gestureHandled = true
                                        enterPopupPipPlayer()
                                    }
                                },
                                onDragEnd = {
                                    totalVerticalDrag = 0f
                                    gestureHandled = false
                                },
                                onDragCancel = {
                                    totalVerticalDrag = 0f
                                    gestureHandled = false
                                }
                            )
                        }
                    }
                    // Layer 3: Fullscreen Pinch-to-Zoom (1.0x - 3.0x) strictly CENTER-LOCKED so video never mismatches screen!
                    .pointerInput(isLocked, isLandscape, isAudioMode, isInPipMode) {
                        if (isLandscape && !isLocked && !isAudioMode && !isInPipMode) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                do {
                                    val event = awaitPointerEvent()
                                    val pressedCount = event.changes.count { it.pressed }
                                    if (pressedCount >= 2) {
                                        val zoomChange = event.calculateZoom()
                                        if (zoomChange != 1f) {
                                            videoZoomScale = (videoZoomScale * zoomChange).coerceIn(1f, 3f)
                                            event.changes.forEach { change ->
                                                if (change.pressed) change.consume()
                                            }
                                        }
                                    }
                                } while (event.changes.any { it.pressed })
                                if (videoZoomScale < 1.05f) {
                                    videoZoomScale = 1f
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                when {
                    isExtractingStream -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                color = palette.accentCyan,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "Loading video stream...",
                                color = Color.White.copy(alpha = 0.9f),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    isAudioMode -> {
                        // Ambient Background Audio Deck View
                        AudioModeCanvas(
                            title = displayTitle,
                            thumbnailUrl = activeDownloadItem?.thumbnailUrl ?: activeVideo?.thumbnailUrl,
                            isPlaying = isPlaying,
                            palette = palette,
                            activePlayingPath = activePlayingPath,
                            onSwitchToVideo = { toggleAudioMode() }
                        )
                    }
                    isPreview -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    transformOrigin = TransformOrigin.Center
                                    scaleX = animatedZoomScale
                                    scaleY = animatedZoomScale
                                    translationX = 0f
                                    translationY = 0f
                                }
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color(0xFF162040), Color(0xFF0B1120))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.play_button),
                                    contentDescription = "Video Preview",
                                    modifier = Modifier.size(54.dp),
                                    colorFilter = ColorFilter.tint(Color.White)
                                )
                                Text(
                                    text = "Cinema Video Canvas",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                    else -> {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    player = exoPlayer
                                    useController = false
                                    resizeMode = currentResizeMode
                                }
                            },
                            update = { view ->
                                view.player = exoPlayer
                                view.useController = false
                                view.resizeMode = currentResizeMode
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    transformOrigin = TransformOrigin.Center
                                    scaleX = animatedZoomScale
                                    scaleY = animatedZoomScale
                                    translationX = 0f
                                    translationY = 0f
                                }
                        )
                    }
                }

                // Double-Tap Left (-10s) Feedback Overlay
                androidx.compose.animation.AnimatedVisibility(
                    visible = doubleTapSide == DoubleTapSeekSide.LEFT,
                    enter = fadeIn() + scaleIn(initialScale = 0.88f),
                    exit = fadeOut() + scaleOut(targetScale = 0.92f),
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 24.dp)
                ) {
                    DoubleTapSeekBadge(
                        isForward = false,
                        seconds = doubleTapSecondsAccumulated,
                        palette = palette
                    )
                }

                // Double-Tap Right (+10s) Feedback Overlay
                androidx.compose.animation.AnimatedVisibility(
                    visible = doubleTapSide == DoubleTapSeekSide.RIGHT,
                    enter = fadeIn() + scaleIn(initialScale = 0.88f),
                    exit = fadeOut() + scaleOut(targetScale = 0.92f),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 24.dp)
                ) {
                    DoubleTapSeekBadge(
                        isForward = true,
                        seconds = doubleTapSecondsAccumulated,
                        palette = palette
                    )
                }

                // Landscape Zoom Indicator & Quick Reset Pill (Removed in landscape mode per requirement)
                androidx.compose.animation.AnimatedVisibility(
                    visible = false,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 56.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xCC0B1120),
                        border = BorderStroke(1.dp, palette.accentCyan.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(role = Role.Button) {
                                videoZoomScale = 1f
                                Toast.makeText(context, "Zoom reset to 1.0x", Toast.LENGTH_SHORT).show()
                            }
                    ) {
                        Text(
                            text = String.format(Locale.ROOT, "%.1fx Center Lock · Reset", videoZoomScale),
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }

                // Lock Floating Button (Visible only when controls are locked)
                androidx.compose.animation.AnimatedVisibility(
                    visible = isLocked && !isInPipMode,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(0xB30B1120))
                            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                            .clickable(role = Role.Button) {
                                isLocked = false
                                showControls = true
                                Toast.makeText(context, "Controls Unlocked", Toast.LENGTH_SHORT).show()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.lock),
                            contentDescription = "Unlock controls",
                            modifier = Modifier.size(20.dp),
                            colorFilter = ColorFilter.tint(Color.White)
                        )
                    }
                }

                // Auto-Hiding Cinematic Gradient Controls Overlay (hidden in PiP popup mode!)
                androidx.compose.animation.AnimatedVisibility(
                    visible = (showControls || isAudioMode) && !isLocked && !isInPipMode,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Top Gradient Scrim
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(84.dp)
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0xD9050814),
                                            Color(0x66050814),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )

                        // Bottom Gradient Scrim
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color(0x73050814),
                                            Color(0xEB050814)
                                        )
                                    )
                                )
                        )

                        // 1A. TOP OVERLAY CONTROL BAR
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                IconButton(
                                    onClick = {
                                        if (isLandscape) {
                                            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                            isLandscape = false
                                        }
                                        onBack()
                                    },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.arrow_left),
                                        contentDescription = "Back",
                                        modifier = Modifier.size(20.dp),
                                        colorFilter = ColorFilter.tint(Color.White)
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = displayTitle,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                // Landscape Quick Zoom Button (Center-Locked 1.0x -> 1.5x -> 2.0x -> 1.0x)
                                if (isLandscape && !isAudioMode) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (videoZoomScale > 1.02f) palette.accentStart else Color(0x660F172A),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                                        modifier = Modifier
                                            .heightIn(min = 34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable(role = Role.Button) {
                                                videoZoomScale = when {
                                                    videoZoomScale < 1.35f -> 1.5f
                                                    videoZoomScale < 1.85f -> 2.0f
                                                    else -> 1.0f
                                                }
                                                Toast.makeText(
                                                    context,
                                                    String.format(Locale.ROOT, "Zoom %.1fx", videoZoomScale),
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                            .semantics { contentDescription = "Cycle landscape zoom level" }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            ZoomLensGlyph(
                                                color = Color.White,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = String.format(Locale.ROOT, "%.1fx", videoZoomScale),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }

                                // Animated Gestures Guide (?) Button
                                OverlayIconControl(
                                    contentDescription = "Player gestures guide",
                                    isActive = showGesturesGuide,
                                    activeBrush = primaryGradient,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        showGesturesGuide = true
                                    }
                                ) {
                                    GestureHelpGlyph(
                                        color = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                // Floating In-App Popup Button
                                if (!isAudioMode) {
                                    OverlayIconControl(
                                        contentDescription = "Minimize to floating popup player",
                                        onClick = { enterPopupPipPlayer() }
                                    ) {
                                        PipPopupGlyph(
                                            color = Color.White,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }

                                // Lock Controls
                                OverlayIconControl(
                                    contentDescription = "Lock controls",
                                    onClick = {
                                        isLocked = true
                                        showControls = false
                                        Toast.makeText(context, "Controls Locked", Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.lock),
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp),
                                        colorFilter = ColorFilter.tint(Color.White)
                                    )
                                }

                                // Loop Video Toggle
                                OverlayIconControl(
                                    contentDescription = if (isLooping) "Disable loop" else "Enable loop",
                                    isActive = isLooping,
                                    activeBrush = primaryGradient,
                                    onClick = {
                                        isLooping = !isLooping
                                        exoPlayer?.repeatMode =
                                            if (isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                                        Toast.makeText(
                                            context,
                                            if (isLooping) "Loop Enabled" else "Loop Off",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.repeat),
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp),
                                        colorFilter = ColorFilter.tint(Color.White)
                                    )
                                }

                                // Fit Mode Toggle (Hidden in Audio Mode)
                                if (!isAudioMode) {
                                    OverlayIconControl(
                                        contentDescription = "Switch video aspect mode",
                                        onClick = {
                                            currentResizeMode = when (currentResizeMode) {
                                                AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                                else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                            }
                                            val modeLabel = when (currentResizeMode) {
                                                AspectRatioFrameLayout.RESIZE_MODE_FIT -> "Fit to Screen"
                                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Crop / Fill"
                                                else -> "Stretch Screen"
                                            }
                                            Toast.makeText(context, modeLabel, Toast.LENGTH_SHORT).show()
                                        }
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.widescreen),
                                            contentDescription = null,
                                            modifier = Modifier.size(17.dp),
                                            colorFilter = ColorFilter.tint(Color.White)
                                        )
                                    }
                                }

                                // Playback Speed Selector
                                Box {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (currentSpeed != 1.0f) palette.accentStart else Color(0x660F172A),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                        modifier = Modifier
                                            .heightIn(min = 34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable(role = Role.Button) { showSpeedMenu = true }
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = "${currentSpeed}x",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                    }

                                    DropdownMenu(
                                        expanded = showSpeedMenu,
                                        onDismissRequest = { showSpeedMenu = false }
                                    ) {
                                        listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = "${speed}x",
                                                        fontWeight = if (speed == currentSpeed) FontWeight.Bold else FontWeight.Normal,
                                                        color = if (speed == currentSpeed) palette.accentStart else MaterialTheme.colorScheme.onSurface
                                                    )
                                                },
                                                onClick = {
                                                    currentSpeed = speed
                                                    exoPlayer?.playbackParameters = PlaybackParameters(speed)
                                                    showSpeedMenu = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 1B. CENTER PLAY / PAUSE / -10s / +10s CONTROLS
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(28.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Rewind -10s
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x7A0B1120))
                                    .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                                    .clickable(role = Role.Button) {
                                        seekByDelta(-10_000L, DoubleTapSeekSide.LEFT)
                                    }
                                    .semantics { contentDescription = "Rewind 10 seconds" },
                                contentAlignment = Alignment.Center
                            ) {
                                SeekTenGlyph(
                                    isForward = false,
                                    color = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            // Gradient Play / Pause Button
                            Box(
                                modifier = Modifier
                                    .size(60.dp)
                                    .shadow(10.dp, CircleShape)
                                    .clip(CircleShape)
                                    .background(primaryGradient)
                                    .border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                                    .clickable(role = Role.Button) {
                                        if (exoPlayer?.isPlaying == true) exoPlayer.pause() else exoPlayer?.play()
                                    }
                                    .semantics {
                                        contentDescription = if (isPlaying) "Pause" else "Play"
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(
                                        id = if (isPlaying) R.drawable.pause else R.drawable.play_button
                                    ),
                                    contentDescription = null,
                                    modifier = Modifier.size(26.dp),
                                    colorFilter = ColorFilter.tint(Color.White)
                                )
                            }

                            // Forward +10s
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x7A0B1120))
                                    .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                                    .clickable(role = Role.Button) {
                                        seekByDelta(10_000L, DoubleTapSeekSide.RIGHT)
                                    }
                                    .semantics { contentDescription = "Forward 10 seconds" },
                                contentAlignment = Alignment.Center
                            ) {
                                SeekTenGlyph(
                                    isForward = true,
                                    color = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        // 1C. BOTTOM SEEKBAR & TIME DISPLAY
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val activePos = if (isSeeking) sliderPositionMs.toLong() else currentPositionMs
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = formatMsToTime(activePos),
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "/",
                                        color = Color.White.copy(alpha = 0.55f),
                                        fontSize = 11.sp
                                    )
                                    Text(
                                        text = formatMsToTime(durationMs),
                                        color = Color.White.copy(alpha = 0.8f),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                if (!isAudioMode) {
                                    IconButton(
                                        onClick = {
                                            isLandscape = !isLandscape
                                            activity?.requestedOrientation = if (isLandscape) {
                                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                            } else {
                                                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                            }
                                        },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Image(
                                            painter = painterResource(
                                                id = if (isLandscape) R.drawable.portrait else R.drawable.landscape_mode
                                            ),
                                            contentDescription = "Toggle orientation",
                                            modifier = Modifier.size(18.dp),
                                            colorFilter = ColorFilter.tint(Color.White)
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "Background audio active",
                                        color = palette.accentCyan,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            // Gradient Interactive Scrub & Tap Progress Slider
                            SlenderVideoSlider(
                                value = if (isSeeking) sliderPositionMs else currentPositionMs.toFloat(),
                                valueRange = 0f..(durationMs.toFloat().coerceAtLeast(1f)),
                                onValueChange = { newValue ->
                                    isSeeking = true
                                    sliderPositionMs = newValue
                                },
                                onValueChangeFinished = {
                                    exoPlayer?.seekTo(sliderPositionMs.toLong())
                                    isSeeking = false
                                },
                                activeBrush = sliderActiveGradient,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // ── 2. STRUCTURED PORTRAIT PLAYLIST & NOW-PLAYING WORKSPACE ──
            if (!isLandscape && !isInPipMode) {
                val lazyListState = rememberLazyListState()
                val headerItemCount = 2 // 0 = Now Playing Card, 1 = Playlist Header + Media Filter Bar
                val edgeThresholdPx = remember(density) { with(density) { 78.dp.toPx() } }

                var isScrollingUp by remember { mutableStateOf(false) }

                // Reset playlist scroll to top when switching tracks so portrait 70% <-> 16:9 scroll always works smoothly!
                LaunchedEffect(activePlayingPath, activeVideo) {
                    lazyListState.scrollToItem(0)
                }

                LaunchedEffect(lazyListState) {
                    var prevIndex = lazyListState.firstVisibleItemIndex
                    var prevOffset = lazyListState.firstVisibleItemScrollOffset

                    snapshotFlow { lazyListState.firstVisibleItemIndex to lazyListState.firstVisibleItemScrollOffset }
                        .collect { (currIndex, currOffset) ->
                            if (currIndex < prevIndex) {
                                isScrollingUp = true
                            } else if (currIndex > prevIndex) {
                                isScrollingUp = false
                            } else {
                                if (currOffset < prevOffset - 8) {
                                    isScrollingUp = true
                                } else if (currOffset > prevOffset + 8) {
                                    isScrollingUp = false
                                }
                            }
                            if (latestIsPortraitVideo) {
                                if (currIndex > 0 || currOffset > 28) {
                                    isPortraitPlayerCollapsed = true
                                } else if (currIndex == 0 && currOffset <= 8 && isScrollingUp) {
                                    isPortraitPlayerCollapsed = false
                                }
                            }
                            prevIndex = currIndex
                            prevOffset = currOffset
                        }
                }

                val showStickyHeader = remember(lazyListState) {
                    derivedStateOf { lazyListState.firstVisibleItemIndex > 0 && isScrollingUp }
                }

                val dragCoordinator = remember(lazyListState) {
                    PlaylistDragCoordinator(
                        listState = lazyListState,
                        headerItemCount = headerItemCount,
                        onMove = { from, to -> movePlaylistItem(from, to) },
                        onSwapHaptic = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    )
                }

                // Smooth continuous auto-scroll while dragging near viewport top or bottom
                LaunchedEffect(dragCoordinator.draggedItemId) {
                    if (dragCoordinator.draggedItemId != null) {
                        while (isActive && dragCoordinator.draggedItemId != null) {
                            val speed = dragCoordinator.edgeScrollSpeedPx
                            if (speed != 0f) {
                                val consumed = lazyListState.scrollBy(speed)
                                if (consumed != 0f) {
                                    dragCoordinator.applyAutoScrollConsumed(consumed, edgeThresholdPx)
                                }
                            }
                            delay(16L)
                        }
                    }
                }

                // Auto-scroll ONLY when the actively playing item changes (never mid-drag!)
                LaunchedEffect(activePlayingPath) {
                    if (dragCoordinator.draggedItemId == null && activePlaylistIndex >= 0) {
                        val targetScrollIndex = (activePlaylistIndex + headerItemCount)
                            .coerceIn(0, (playlistItems.size + headerItemCount - 1).coerceAtLeast(0))
                        lazyListState.animateScrollToItem(targetScrollIndex)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to palette.canvasGradientTop,
                                    0.24f to palette.canvas,
                                    1.0f to palette.canvas
                                )
                            )
                        )
                ) {
                    // Floating Sticky Now Playing Card (Appears smoothly when scrolling UP)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showStickyHeader.value,
                        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .zIndex(20f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = palette.surfaceElevated,
                            border = BorderStroke(1.dp, palette.border),
                            shadowElevation = 10.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            NowPlayingCardContent(
                                displayTitle = displayTitle,
                                isAudioMode = isAudioMode,
                                activePlaylistIndex = activePlaylistIndex,
                                playlistItemsCount = playlistItems.size,
                                activeVideo = activeVideo,
                                isLooping = isLooping,
                                activeDownloadItem = activeDownloadItem,
                                activePlayingPath = activePlayingPath,
                                palette = palette,
                                primaryGradient = primaryGradient,
                                onPrevClick = { playAdjacentItem(-1) },
                                onNextClick = { playAdjacentItem(1) },
                                onLoopClick = {
                                    isLooping = !isLooping
                                    exoPlayer?.repeatMode = if (isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                                },
                                onAudioModeClick = { toggleAudioMode() },
                                onShareClick = {
                                    shareCurrentlyPlayingMedia(
                                        context = context,
                                        activeItem = activeDownloadItem,
                                        activePlayingPath = activePlayingPath,
                                        activeVideo = activeVideo,
                                        displayTitle = displayTitle
                                    )
                                },
                                onDownloadClick = {
                                    if (activeVideo != null) {
                                        onDownloadVideo(activeVideo!!.videoUrl)
                                    }
                                }
                            )
                        }
                    }

                    LazyColumn(
                        state = lazyListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Item 0: Now Playing Header & Quick Action Controls Card
                        item(key = "now_playing_header_card") {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = palette.surface,
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                NowPlayingCardContent(
                                    displayTitle = displayTitle,
                                    isAudioMode = isAudioMode,
                                    activePlaylistIndex = activePlaylistIndex,
                                    playlistItemsCount = playlistItems.size,
                                    activeVideo = activeVideo,
                                    isLooping = isLooping,
                                    activeDownloadItem = activeDownloadItem,
                                    activePlayingPath = activePlayingPath,
                                    palette = palette,
                                    primaryGradient = primaryGradient,
                                    onPrevClick = { playAdjacentItem(-1) },
                                    onNextClick = { playAdjacentItem(1) },
                                    onLoopClick = {
                                        isLooping = !isLooping
                                        exoPlayer?.repeatMode = if (isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                                    },
                                    onAudioModeClick = { toggleAudioMode() },
                                    onShareClick = {
                                        shareCurrentlyPlayingMedia(
                                            context = context,
                                            activeItem = activeDownloadItem,
                                            activePlayingPath = activePlayingPath,
                                            activeVideo = activeVideo,
                                            displayTitle = displayTitle
                                        )
                                    },
                                    onDownloadClick = {
                                        if (activeVideo != null) {
                                            onDownloadVideo(activeVideo!!.videoUrl)
                                        }
                                    }
                                )
                            }
                        }

                        // Item 1: Playlist Section Header + All / Video / Audio Media Filter Bar
                        item(key = "playlist_section_header") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 2.dp, vertical = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Text(
                                            text = "Up next",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.textPrimary
                                        )
                                        Text(
                                            text = "Drag grip to reorder · Auto-plays next",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted
                                        )
                                    }

                                    Text(
                                        text = "${playlistItems.size} ${if (playlistItems.size == 1) "item" else "items"}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.accentStart
                                    )
                                }

                                // 3-Segment Filter: All / Videos / Audio (APK files strictly excluded)
                                PlayerPlaylistFilterBar(
                                    selectedFilter = playerMediaFilter,
                                    totalCount = allPlaylistItems.size,
                                    videoCount = videoOnlyCount,
                                    audioCount = audioOnlyCount,
                                    palette = palette,
                                    onSelectFilter = { nextFilter ->
                                        playerMediaFilter = nextFilter
                                    }
                                )
                            }
                        }

                        // Reorderable Playlist Items
                        itemsIndexed(playlistItems, key = { _, item -> item.id }) { index, item ->
                            val isCurrentPlaying = (item.savedPath ?: item.savedUri) == activePlayingPath ||
                                    item.title.equals(displayTitle, ignoreCase = true)
                            val isDraggingThis = dragCoordinator.draggedItemId == item.id

                            EnhancedReorderablePlaylistCard(
                                item = item,
                                index = index,
                                isPlaying = isCurrentPlaying,
                                isDragging = isDraggingThis,
                                dragOffsetY = if (isDraggingThis) dragCoordinator.draggedItemOffsetY else 0f,
                                palette = palette,
                                onDragStart = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    dragCoordinator.startDrag(item.id)
                                },
                                onDragDelta = { deltaY ->
                                    dragCoordinator.onDragDelta(deltaY, edgeThresholdPx)
                                },
                                onDragEnd = { dragCoordinator.endDrag() },
                                onClick = { playPlaylistItem(item) }
                            )
                        }
                    }
                }
            }
        }

        // Animated Interactive Gestures Coach-Marks Walkthrough Overlay
        AnimatedVisibility(
            visible = showGesturesGuide && !isInPipMode && !isInAppPopup,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(200)),
            modifier = Modifier
                .fillMaxSize()
                .zIndex(90f)
        ) {
            PlayerGesturesGuideOverlay(
                palette = palette,
                onDismiss = {
                    showGesturesGuide = false
                    SettingsRepository.setPlayerGestureGuideSeen(context, true)
                }
            )
        }
    }
}

@Composable
private fun AudioModeCanvas(
    title: String,
    thumbnailUrl: String?,
    isPlaying: Boolean,
    palette: PlayerScreenPalette,
    activePlayingPath: String? = null,
    onSwitchToVideo: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "audioBars")
    val barPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "audioBarPhase"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF1E3A8A),
                        Color(0xFF172554),
                        Color(0xFF070B17)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        val context = LocalContext.current
        val remoteUrl = remember(thumbnailUrl) {
            if (!thumbnailUrl.isNullOrBlank()) thumbnailUrl else ""
        }
        var localBitmap by remember(activePlayingPath) {
            mutableStateOf<Bitmap?>(null)
        }
        LaunchedEffect(activePlayingPath, remoteUrl) {
            if (remoteUrl.isBlank() && !activePlayingPath.isNullOrBlank()) {
                withContext(Dispatchers.IO) {
                    val bmp = LocalThumbnailHelper.getLocalThumbnail(context, activePlayingPath, true)
                        ?: LocalThumbnailHelper.getLocalThumbnail(context, activePlayingPath, false)
                    withContext(Dispatchers.Main) {
                        localBitmap = bmp
                    }
                }
            }
        }

        // Subtle Ambient Album Artwork / Video Frame in Background
        when {
            remoteUrl.isNotBlank() -> {
                AsyncImage(
                    model = remoteUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = 0.16f },
                    error = if (localBitmap != null) {
                        remember(localBitmap) { BitmapPainter(localBitmap!!.asImageBitmap()) }
                    } else null
                )
            }
            localBitmap != null -> {
                Image(
                    bitmap = localBitmap!!.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = 0.16f }
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            // Subtle Animated Audio Level Indicator (Top of center controls)
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .height(22.dp)
                    .padding(bottom = 2.dp)
            ) {
                val baseHeights = listOf(0.45f, 0.9f, 0.65f, 1.0f, 0.55f)
                baseHeights.forEachIndexed { idx, base ->
                    val dynamicFactor = if (isPlaying) {
                        val wave = ((barPhase + idx * 0.22f) % 1f)
                        0.35f + (base * (0.4f + 0.6f * kotlin.math.abs(wave - 0.5f) * 2f))
                    } else {
                        0.28f
                    }
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .fillMaxHeight(dynamicFactor.coerceIn(0.22f, 1f))
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(palette.accentCyan, palette.accentEnd)
                                )
                            )
                    )
                }
            }

            Spacer(modifier = Modifier.height(54.dp))

            // Switch back to Video quick chip below play button
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0x880B1120),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button, onClick = onSwitchToVideo)
            ) {
                Text(
                    text = "Switch to video",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun NowPlayingCardContent(
    displayTitle: String,
    isAudioMode: Boolean,
    activePlaylistIndex: Int,
    playlistItemsCount: Int,
    activeVideo: TrendingVideo?,
    isLooping: Boolean,
    activeDownloadItem: DownloadItem?,
    activePlayingPath: String?,
    palette: PlayerScreenPalette,
    primaryGradient: Brush,
    onPrevClick: () -> Unit,
    onNextClick: () -> Unit,
    onLoopClick: () -> Unit,
    onAudioModeClick: () -> Unit,
    onShareClick: () -> Unit,
    onDownloadClick: () -> Unit
) {
    val canPrev = activePlaylistIndex > 0
    val canNext = activePlaylistIndex >= 0 && activePlaylistIndex < playlistItemsCount - 1

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Compact Title + 1-Line Track Metadata
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = displayTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 19.sp
            )

            val metadataLine = when {
                isAudioMode && activePlaylistIndex >= 0 ->
                    "Audio mode · Track ${activePlaylistIndex + 1} of $playlistItemsCount"
                isAudioMode ->
                    "Audio mode · Background playback enabled"
                activeVideo != null ->
                    "${activeVideo.channelName} · ${activeVideo.viewsText}"
                activePlaylistIndex >= 0 ->
                    "Track ${activePlaylistIndex + 1} of $playlistItemsCount · Local media"
                else ->
                    "Local playback"
            }

            Text(
                text = metadataLine,
                style = MaterialTheme.typography.labelSmall,
                color = if (isAudioMode) palette.accentStart else palette.textMuted,
                fontWeight = if (isAudioMode) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Single Compact Action Row: [Prev Icon] [Next Icon] [Audio mode] [Share] (Loop removed!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Prev Track Icon Button
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = palette.surfaceSubtle,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = canPrev, role = Role.Button, onClick = onPrevClick)
                    .semantics { contentDescription = "Previous track" }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    SkipTrackGlyph(
                        isNext = false,
                        color = if (canPrev) palette.textPrimary else palette.textMuted.copy(alpha = 0.42f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Next Track Icon Button
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = palette.surfaceSubtle,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = canNext, role = Role.Button, onClick = onNextClick)
                    .semantics { contentDescription = "Next track" }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    SkipTrackGlyph(
                        isNext = true,
                        color = if (canNext) palette.textPrimary else palette.textMuted.copy(alpha = 0.42f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Audio Mode Toggle Chip
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .then(
                        if (isAudioMode) {
                            Modifier.background(primaryGradient)
                        } else {
                            Modifier
                                .background(palette.surfaceSubtle)
                                .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                        }
                    )
                    .clickable(role = Role.Button, onClick = onAudioModeClick)
                    .semantics {
                        contentDescription = if (isAudioMode) "Disable audio mode" else "Enable background audio mode"
                    },
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    HeadphonesGlyph(
                        color = if (isAudioMode) Color.White else palette.accentStart,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (isAudioMode) "Audio on" else "Audio mode",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isAudioMode) Color.White else palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Share File Chip
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = palette.surfaceSubtle,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier
                    .weight(if (activeVideo != null) 0.78f else 0.92f)
                    .height(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button, onClick = onShareClick)
                    .semantics { contentDescription = "Share playing file" }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        tint = palette.accentStart,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Share",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 1
                    )
                }
            }

            if (activeVideo != null) {
                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(primaryGradient)
                        .clickable(role = Role.Button, onClick = onDownloadClick)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Save",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private fun isAudioDownloadItem(item: DownloadItem): Boolean {
    val ext = item.extension.lowercase(Locale.ROOT)
    return item.isAudioOnly || ext in setOf("mp3", "m4a", "opus", "aac", "wav", "ogg", "flac")
}

@Composable
private fun PlayerPlaylistFilterBar(
    selectedFilter: MediaFilterType,
    totalCount: Int,
    videoCount: Int,
    audioCount: Int,
    palette: PlayerScreenPalette,
    onSelectFilter: (MediaFilterType) -> Unit
) {
    val options = listOf(
        Triple(MediaFilterType.ALL, "All", totalCount),
        Triple(MediaFilterType.VIDEO, "Videos", videoCount),
        Triple(MediaFilterType.AUDIO, "Audio", audioCount)
    )
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.surfaceSubtle,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { (filter, label, count) ->
                val isSelected = selectedFilter == filter
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .then(
                            if (isSelected) {
                                Modifier.background(
                                    Brush.horizontalGradient(listOf(palette.accentStart, palette.accentEnd))
                                )
                            } else {
                                Modifier
                            }
                        )
                        .clickable(role = Role.Button) { onSelectFilter(filter) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$label ($count)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) Color.White else palette.textSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun DoubleTapSeekBadge(
    isForward: Boolean,
    seconds: Int,
    palette: PlayerScreenPalette
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xCC0B1120),
        border = BorderStroke(1.dp, palette.accentCyan.copy(alpha = 0.5f))
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            SeekTenGlyph(
                isForward = isForward,
                color = palette.accentCyan,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = if (isForward) "+${seconds}s" else "-${seconds}s",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun OverlayIconControl(
    contentDescription: String,
    isActive: Boolean = false,
    activeBrush: Brush? = null,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .then(
                if (isActive && activeBrush != null) {
                    Modifier.background(activeBrush)
                } else {
                    Modifier.background(Color(0x660F172A))
                }
            )
            .border(1.dp, Color.White.copy(alpha = if (isActive) 0.45f else 0.16f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun QuickControlChip(
    label: String,
    palette: PlayerScreenPalette,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isActive: Boolean = false,
    onClick: () -> Unit
) {
    val activeBrush = Brush.horizontalGradient(listOf(palette.accentStart, palette.accentEnd))
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (isActive) {
                    Modifier.background(activeBrush)
                } else {
                    Modifier
                        .background(palette.surfaceSubtle)
                        .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                }
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = when {
                isActive -> Color.White
                enabled -> palette.textPrimary
                else -> palette.textMuted.copy(alpha = 0.5f)
            },
            maxLines = 1
        )
    }
}

@Composable
private fun EnhancedReorderablePlaylistCard(
    item: DownloadItem,
    index: Int,
    isPlaying: Boolean,
    isDragging: Boolean,
    dragOffsetY: Float,
    palette: PlayerScreenPalette,
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (isDragging) 1.025f else 1.0f,
        label = "playlistCardScale"
    )
    val shadowDp by animateDpAsState(
        targetValue = if (isDragging) 14.dp else 0.dp,
        label = "playlistCardShadow"
    )

    val cardBackgroundBrush = when {
        isDragging -> Brush.horizontalGradient(
            listOf(palette.draggingCardStart, palette.draggingCardEnd)
        )
        isPlaying -> Brush.horizontalGradient(
            listOf(palette.playingCardStart, palette.playingCardEnd)
        )
        else -> Brush.horizontalGradient(
            listOf(palette.surface, palette.surface)
        )
    }

    val borderColor = when {
        isDragging -> palette.draggingBorder
        isPlaying -> palette.playingBorder
        else -> palette.border
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (isDragging) 10f else 0f)
            .graphicsLayer {
                translationY = if (isDragging) dragOffsetY else 0f
                scaleX = scale
                scaleY = scale
                shadowElevation = shadowDp.toPx()
                shape = RoundedCornerShape(16.dp)
                clip = false
            }
            .clip(RoundedCornerShape(16.dp))
            .background(cardBackgroundBrush)
            .border(
                width = if (isDragging || isPlaying) 1.25.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(enabled = !isDragging, role = Role.Button, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Generous 44dp Touch-Target Drag Handle on Left
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .height(52.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .pointerInput(item.id) {
                        detectDragGestures(
                            onDragStart = { onDragStart() },
                            onDragEnd = { onDragEnd() },
                            onDragCancel = { onDragEnd() },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                onDragDelta(dragAmount.y)
                            }
                        )
                    }
                    .semantics {
                        contentDescription = "Drag to reorder item ${index + 1}"
                    },
                contentAlignment = Alignment.Center
            ) {
                DragGripDotsGlyph(
                    color = if (isDragging) palette.accentStart else palette.textMuted,
                    modifier = Modifier.size(width = 14.dp, height = 20.dp)
                )
            }

            // 16:10 Rounded Thumbnail with Active Play Overlay
            val context = LocalContext.current
            Box(
                modifier = Modifier
                    .size(width = 76.dp, height = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surfaceSubtle)
                    .border(1.dp, palette.border, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                val remoteThumbnailUrl = remember(item) {
                    if (!item.thumbnailUrl.isNullOrBlank()) item.thumbnailUrl
                    else if (item.url.isNotBlank() && !item.url.startsWith("file://") && !item.url.startsWith("content://")) deriveYouTubeThumbnail(item.url)
                    else ""
                }
                val isEphemeralSocial = remember(remoteThumbnailUrl, item.url) {
                    LocalThumbnailHelper.isEphemeralSocialThumbnail(remoteThumbnailUrl) ||
                            LocalThumbnailHelper.isEphemeralSocialThumbnail(item.url)
                }
                var remoteLoadFailed by remember(item.id, remoteThumbnailUrl) { mutableStateOf(false) }

                var localBitmap by remember(item.id, item.savedPath, item.savedUri) {
                    mutableStateOf<Bitmap?>(null)
                }

                LaunchedEffect(item.id, item.savedPath, item.savedUri, item.url) {
                    withContext(Dispatchers.IO) {
                        val bmp = LocalThumbnailHelper.getLocalThumbnailForItem(context, item)
                        if (bmp != null) {
                            withContext(Dispatchers.Main) {
                                localBitmap = bmp
                            }
                        }
                    }
                }

                val preferLocalFrame = localBitmap != null &&
                        (remoteThumbnailUrl.isBlank() || remoteLoadFailed || (isEphemeralSocial && !item.isAudioOnly))

                if (localBitmap != null) {
                    Image(
                        bitmap = localBitmap!!.asImageBitmap(),
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    PlayerMediaGlyph(
                        isAudio = item.isAudioOnly,
                        color = palette.accentStart,
                        modifier = Modifier.size(22.dp)
                    )
                }

                if (remoteThumbnailUrl.isNotBlank() && !remoteLoadFailed && !preferLocalFrame) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(remoteThumbnailUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = item.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        onError = { remoteLoadFailed = true }
                    )
                }

                if (isPlaying) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x990B1120)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(palette.accentStart, palette.accentEnd)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Currently playing",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Title & Clean Unboxed Metadata
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (isPlaying) palette.accentStart else palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 18.sp
                )

                val sizeText = if (item.fileSizeBytes > 0) formatFileSize(item.fileSizeBytes) else "Media"
                val statusLabel = if (isPlaying) "Now playing · " else ""
                Text(
                    text = "$statusLabel$sizeText · ${item.extension.uppercase()}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isPlaying) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isPlaying) palette.accentEnd else palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Public compatibility overload preserved for any external callers referencing
 * ReorderablePlaylistItemCard directly.
 */
@Composable
fun ReorderablePlaylistItemCard(
    item: DownloadItem,
    index: Int,
    totalCount: Int,
    isPlaying: Boolean,
    onMoveToPosition: (fromIndex: Int, toIndex: Int) -> Unit,
    onCheckAutoScroll: (deltaY: Float) -> Unit = {},
    onClick: () -> Unit
) {
    val palette = rememberPlayerPalette()
    var isDragging by remember { mutableStateOf(false) }
    var dragAccumulatedY by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val rowHeightPx = remember(density) { with(density) { 74.dp.toPx() } }

    val currentIndexState by rememberUpdatedState(index)
    val currentTotalState by rememberUpdatedState(totalCount)

    EnhancedReorderablePlaylistCard(
        item = item,
        index = index,
        isPlaying = isPlaying,
        isDragging = isDragging,
        dragOffsetY = dragAccumulatedY,
        palette = palette,
        onDragStart = {
            isDragging = true
            dragAccumulatedY = 0f
        },
        onDragDelta = { deltaY ->
            dragAccumulatedY += deltaY
            val steps = (dragAccumulatedY / rowHeightPx).toInt()
            if (steps != 0) {
                val currIdx = currentIndexState
                val total = currentTotalState
                val targetIndex = (currIdx + steps).coerceIn(0, total - 1)
                if (targetIndex != currIdx) {
                    onMoveToPosition(currIdx, targetIndex)
                    dragAccumulatedY -= (targetIndex - currIdx) * rowHeightPx
                }
            }
            onCheckAutoScroll(deltaY)
        },
        onDragEnd = {
            isDragging = false
            dragAccumulatedY = 0f
        },
        onClick = onClick
    )
}

fun formatMsToTime(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSeconds = TimeUnit.MILLISECONDS.toSeconds(ms)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val remainingSeconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, remainingSeconds)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", minutes, remainingSeconds)
    }
}

@Composable
fun SlenderVideoSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
    activeBrush: Brush = Brush.horizontalGradient(
        listOf(Color(0xFF2563EB), Color(0xFF6366F1), Color(0xFF38BDF8))
    )
) {
    val totalRange = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1f)
    val currentRatio = ((value - valueRange.start) / totalRange).coerceIn(0f, 1f)
    val density = LocalDensity.current

    val latestRange by rememberUpdatedState(valueRange)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnFinished by rememberUpdatedState(onValueChangeFinished)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(26.dp)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { offset ->
                        val range = latestRange
                        val span = (range.endInclusive - range.start).coerceAtLeast(1f)
                        val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        latestOnValueChange(range.start + ratio * span)
                        latestOnFinished()
                    }
                )
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = { latestOnFinished() },
                    onDragCancel = { latestOnFinished() },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val range = latestRange
                        val span = (range.endInclusive - range.start).coerceAtLeast(1f)
                        val ratio = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        latestOnValueChange(range.start + ratio * span)
                    }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val thumbSizeDp = 12.dp
        val thumbSizePx = with(density) { thumbSizeDp.toPx() }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.28f))
        )

        Box(
            modifier = Modifier
                .fillMaxWidth(currentRatio)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(activeBrush)
        )

        val thumbOffsetPx = ((widthPx * currentRatio) - (thumbSizePx / 2f))
            .coerceIn(0f, (widthPx - thumbSizePx).coerceAtLeast(0f))

        Box(
            modifier = Modifier
                .offset(x = with(density) { thumbOffsetPx.toDp() })
                .size(thumbSizeDp)
                .shadow(4.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White)
                .border(2.dp, Color(0xFF38BDF8), CircleShape)
        )
    }
}

@Composable
fun PlayerActionButton(
    iconText: String? = null,
    iconRes: Int? = null,
    label: String,
    iconColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    val palette = rememberPlayerPalette()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(palette.surfaceSubtle)
                .border(1.dp, palette.border, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (iconRes != null) {
                Image(
                    painter = painterResource(id = iconRes),
                    contentDescription = label,
                    modifier = Modifier.size(20.dp)
                )
            } else if (iconText != null) {
                Text(iconText, fontSize = 16.sp, color = iconColor)
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = palette.textPrimary
        )
    }
}

/**
 * Self-contained geometric vector glyphs so VideoPlayerScreen needs no extra
 * icon dependencies beyond material-icons-core.
 */
@Composable
private fun DragGripDotsGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val radius = size.width * 0.14f
        val col1 = size.width * 0.28f
        val col2 = size.width * 0.72f
        val rows = listOf(size.height * 0.20f, size.height * 0.50f, size.height * 0.80f)
        rows.forEach { y ->
            drawCircle(color = color, radius = radius, center = Offset(col1, y))
            drawCircle(color = color, radius = radius, center = Offset(col2, y))
        }
    }
}

@Composable
private fun HeadphonesGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.12f
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val inset = size.minDimension * 0.14f

        // Headband arc
        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = Size(size.width - inset * 2, size.height * 0.78f),
            style = stroke
        )
        // Left ear cup
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.10f, size.height * 0.50f),
            size = Size(size.width * 0.20f, size.height * 0.36f),
            cornerRadius = CornerRadius(size.minDimension * 0.09f, size.minDimension * 0.09f)
        )
        // Right ear cup
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.70f, size.height * 0.50f),
            size = Size(size.width * 0.20f, size.height * 0.36f),
            cornerRadius = CornerRadius(size.minDimension * 0.09f, size.minDimension * 0.09f)
        )
    }
}

@Composable
private fun ZoomLensGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.13f
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        val radius = size.minDimension * 0.30f
        val center = Offset(size.width * 0.42f, size.height * 0.42f)

        drawCircle(color = color, radius = radius, center = center, style = stroke)
        drawLine(
            color = color,
            start = Offset(center.x + radius * 0.72f, center.y + radius * 0.72f),
            end = Offset(size.width * 0.88f, size.height * 0.88f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun SeekTenGlyph(
    isForward: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.10f
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val inset = size.minDimension * 0.16f
        val arcSize = Size(size.width - inset * 2, size.height - inset * 2)

        if (isForward) {
            drawArc(
                color = color,
                startAngle = -75f,
                sweepAngle = 275f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = stroke
            )
            val arrow = Path().apply {
                moveTo(size.width * 0.56f, size.height * 0.08f)
                lineTo(size.width * 0.72f, size.height * 0.22f)
                lineTo(size.width * 0.52f, size.height * 0.30f)
            }
            drawPath(path = arrow, color = color, style = stroke)
        } else {
            drawArc(
                color = color,
                startAngle = -105f,
                sweepAngle = -275f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = stroke
            )
            val arrow = Path().apply {
                moveTo(size.width * 0.44f, size.height * 0.08f)
                lineTo(size.width * 0.28f, size.height * 0.22f)
                lineTo(size.width * 0.48f, size.height * 0.30f)
            }
            drawPath(path = arrow, color = color, style = stroke)
        }
    }
}

@Composable
private fun PlayerMediaGlyph(
    isAudio: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.10f
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        if (isAudio) {
            drawLine(
                color = color,
                start = Offset(size.width * 0.40f, size.height * 0.72f),
                end = Offset(size.width * 0.40f, size.height * 0.22f),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
            drawLine(
                color = color,
                start = Offset(size.width * 0.40f, size.height * 0.22f),
                end = Offset(size.width * 0.76f, size.height * 0.16f),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
            drawLine(
                color = color,
                start = Offset(size.width * 0.76f, size.height * 0.16f),
                end = Offset(size.width * 0.76f, size.height * 0.64f),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
            drawCircle(color = color, radius = size.minDimension * 0.12f, center = Offset(size.width * 0.30f, size.height * 0.74f))
            drawCircle(color = color, radius = size.minDimension * 0.12f, center = Offset(size.width * 0.66f, size.height * 0.66f))
        } else {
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
private fun SkipTrackGlyph(
    isNext: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val barWidth = w * 0.14f
        if (isNext) {
            val tri = Path().apply {
                moveTo(w * 0.16f, h * 0.18f)
                lineTo(w * 0.66f, h * 0.50f)
                lineTo(w * 0.16f, h * 0.82f)
                close()
            }
            drawPath(tri, color = color)
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.72f, h * 0.18f),
                size = Size(barWidth, h * 0.64f),
                cornerRadius = CornerRadius(barWidth / 2f)
            )
        } else {
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.14f, h * 0.18f),
                size = Size(barWidth, h * 0.64f),
                cornerRadius = CornerRadius(barWidth / 2f)
            )
            val tri = Path().apply {
                moveTo(w * 0.84f, h * 0.18f)
                lineTo(w * 0.34f, h * 0.50f)
                lineTo(w * 0.84f, h * 0.82f)
                close()
            }
            drawPath(tri, color = color)
        }
    }
}

@Composable
private fun PipPopupGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.11f
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.10f, size.height * 0.16f),
            size = Size(size.width * 0.80f, size.height * 0.68f),
            cornerRadius = CornerRadius(size.minDimension * 0.14f),
            style = stroke
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.48f, size.height * 0.46f),
            size = Size(size.width * 0.34f, size.height * 0.28f),
            cornerRadius = CornerRadius(size.minDimension * 0.08f)
        )
    }
}

@Composable
private fun GestureHelpGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val sw = size.minDimension * 0.12f
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawCircle(
            color = color,
            radius = size.minDimension * 0.44f,
            style = stroke
        )
        val qPath = Path().apply {
            moveTo(size.width * 0.37f, size.height * 0.37f)
            cubicTo(
                size.width * 0.37f, size.height * 0.24f,
                size.width * 0.63f, size.height * 0.24f,
                size.width * 0.63f, size.height * 0.39f
            )
            cubicTo(
                size.width * 0.63f, size.height * 0.48f,
                size.width * 0.50f, size.height * 0.49f,
                size.width * 0.50f, size.height * 0.59f
            )
        }
        drawPath(qPath, color = color, style = stroke)
        drawCircle(
            color = color,
            radius = sw * 0.58f,
            center = Offset(size.width * 0.50f, size.height * 0.74f)
        )
    }
}

@Composable
private fun PopupExpandGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val sw = size.minDimension * 0.13f
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        // Top-right outward arrow
        val tr = Path().apply {
            moveTo(size.width * 0.56f, size.height * 0.18f)
            lineTo(size.width * 0.82f, size.height * 0.18f)
            lineTo(size.width * 0.82f, size.height * 0.44f)
        }
        drawPath(tr, color = color, style = stroke)
        drawLine(color, Offset(size.width * 0.54f, size.height * 0.46f), Offset(size.width * 0.80f, size.height * 0.20f), strokeWidth = sw, cap = StrokeCap.Round)
        // Bottom-left outward arrow
        val bl = Path().apply {
            moveTo(size.width * 0.44f, size.height * 0.82f)
            lineTo(size.width * 0.18f, size.height * 0.82f)
            lineTo(size.width * 0.18f, size.height * 0.56f)
        }
        drawPath(bl, color = color, style = stroke)
        drawLine(color, Offset(size.width * 0.46f, size.height * 0.54f), Offset(size.width * 0.20f, size.height * 0.80f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
private fun PopupCloseGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val sw = size.minDimension * 0.14f
        drawLine(color, Offset(size.width * 0.22f, size.height * 0.22f), Offset(size.width * 0.78f, size.height * 0.78f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(color, Offset(size.width * 0.78f, size.height * 0.22f), Offset(size.width * 0.22f, size.height * 0.78f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
private fun PopupPlayPauseGlyph(
    isPlaying: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (isPlaying) {
            val barW = size.width * 0.22f
            drawRoundRect(
                color = color,
                topLeft = Offset(size.width * 0.20f, size.height * 0.16f),
                size = Size(barW, size.height * 0.68f),
                cornerRadius = CornerRadius(barW / 2f)
            )
            drawRoundRect(
                color = color,
                topLeft = Offset(size.width * 0.58f, size.height * 0.16f),
                size = Size(barW, size.height * 0.68f),
                cornerRadius = CornerRadius(barW / 2f)
            )
        } else {
            val tri = Path().apply {
                moveTo(size.width * 0.26f, size.height * 0.16f)
                lineTo(size.width * 0.84f, size.height * 0.50f)
                lineTo(size.width * 0.26f, size.height * 0.84f)
                close()
            }
            drawPath(tri, color = color)
        }
    }
}

/**
 * In-App Draggable Floating Popup Video Player:
 * Keeps the exact same ExoPlayer playing seamlessly in a movable mini-window
 * while the user freely navigates Home, My Files, Queue, Downloads, Me, Search, and Browser!
 */
@OptIn(UnstableApi::class)
@Composable
private fun InAppFloatingVideoPopup(
    exoPlayer: ExoPlayer?,
    isPreview: Boolean,
    isPlaying: Boolean,
    isPortraitVideo: Boolean,
    isAudioMode: Boolean,
    displayTitle: String,
    currentPositionMs: Long,
    durationMs: Long,
    hasPrevious: Boolean,
    hasNext: Boolean,
    containerSize: IntSize,
    palette: PlayerScreenPalette,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onExpand: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    var isLargePopup by remember { mutableStateOf(false) }
    var showPopupControls by remember { mutableStateOf(true) }
    var popupSize by remember { mutableStateOf(IntSize.Zero) }
    var offsetX by remember { mutableFloatStateOf(Float.NaN) }
    var offsetY by remember { mutableFloatStateOf(Float.NaN) }

    LaunchedEffect(showPopupControls, isPlaying) {
        if (showPopupControls && isPlaying) {
            delay(3200L)
            showPopupControls = false
        }
    }

    val targetWidthDp = when {
        isPortraitVideo && isLargePopup -> 182.dp
        isPortraitVideo -> 146.dp
        isLargePopup -> 286.dp
        else -> 232.dp
    }
    val targetHeightDp = when {
        isPortraitVideo && isLargePopup -> 276.dp
        isPortraitVideo -> 222.dp
        isLargePopup -> 168.dp
        else -> 136.dp
    }
    val animatedWidth by animateDpAsState(targetValue = targetWidthDp, animationSpec = tween(220), label = "popupWidth")
    val animatedHeight by animateDpAsState(targetValue = targetHeightDp, animationSpec = tween(220), label = "popupHeight")

    val marginPx = with(density) { 12.dp.toPx() }
    val topSafePx = with(density) { 54.dp.toPx() }
    val bottomSafePx = with(density) { 96.dp.toPx() }

    LaunchedEffect(containerSize, popupSize) {
        if (containerSize.width > 0 && containerSize.height > 0 && popupSize.width > 0 && popupSize.height > 0) {
            val maxX = (containerSize.width - popupSize.width - marginPx).coerceAtLeast(marginPx)
            val maxY = (containerSize.height - popupSize.height - bottomSafePx).coerceAtLeast(topSafePx)
            if (offsetX.isNaN() || offsetY.isNaN()) {
                offsetX = maxX
                offsetY = maxY
            } else {
                offsetX = offsetX.coerceIn(marginPx, maxX)
                offsetY = offsetY.coerceIn(topSafePx, maxY)
            }
        }
    }

    val safeMaxX = if (containerSize.width > 0 && popupSize.width > 0) {
        (containerSize.width - popupSize.width - marginPx).coerceAtLeast(marginPx)
    } else marginPx
    val safeMaxY = if (containerSize.height > 0 && popupSize.height > 0) {
        (containerSize.height - popupSize.height - bottomSafePx).coerceAtLeast(topSafePx)
    } else topSafePx

    val effectiveX = if (offsetX.isNaN()) safeMaxX.roundToInt() else offsetX.coerceIn(marginPx, safeMaxX).roundToInt()
    val effectiveY = if (offsetY.isNaN()) safeMaxY.roundToInt() else offsetY.coerceIn(topSafePx, safeMaxY).roundToInt()
    val progressFraction = if (durationMs > 0L) (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    Surface(
        modifier = modifier
            .offset { IntOffset(effectiveX, effectiveY) }
            .size(width = animatedWidth, height = animatedHeight)
            .onSizeChanged { popupSize = it }
            .shadow(18.dp, RoundedCornerShape(18.dp), ambientColor = palette.accentStart, spotColor = palette.accentStart)
            .pointerInput(containerSize, popupSize) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val curX = if (offsetX.isNaN()) safeMaxX else offsetX
                    val curY = if (offsetY.isNaN()) safeMaxY else offsetY
                    offsetX = (curX + dragAmount.x).coerceIn(marginPx, safeMaxX)
                    offsetY = (curY + dragAmount.y).coerceIn(topSafePx, safeMaxY)
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { showPopupControls = !showPopupControls },
                    onDoubleTap = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onExpand()
                    }
                )
            },
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF070B17),
        border = BorderStroke(1.3.dp, palette.accentStart.copy(alpha = 0.72f))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (!isPreview && !isAudioMode && exoPlayer != null) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        }
                    },
                    update = { view ->
                        if (view.player !== exoPlayer) {
                            view.player = exoPlayer
                        }
                        view.useController = false
                        view.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(listOf(Color(0xFF1E293B), Color(0xFF0B1120)))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = displayTitle,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }

            // Glass Overlay Controls (Tap popup to show/hide; double-tap to expand)
            AnimatedVisibility(
                visible = showPopupControls,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(180)),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x73050814))
                ) {
                    // Top Row: Expand + Size Toggle + Close
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x990B1120))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onExpand()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                PopupExpandGlyph(color = Color.White, modifier = Modifier.size(14.dp))
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0x990B1120),
                                modifier = Modifier
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        isLargePopup = !isLargePopup
                                    }
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 7.dp)
                                ) {
                                    Text(
                                        text = if (isLargePopup) "S" else "L",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(0xB3991B1B))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onClose()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            PopupCloseGlyph(color = Color.White, modifier = Modifier.size(13.dp))
                        }
                    }

                    // Center Playback Controls: Prev / Play-Pause / Next
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (hasPrevious) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x800B1120))
                                    .clickable { onPrevious() },
                                contentAlignment = Alignment.Center
                            ) {
                                SkipTrackGlyph(isNext = false, color = Color.White, modifier = Modifier.size(14.dp))
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(listOf(palette.accentStart, palette.accentEnd))
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onTogglePlayPause()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            PopupPlayPauseGlyph(
                                isPlaying = isPlaying,
                                color = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        if (hasNext) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x800B1120))
                                    .clickable { onNext() },
                                contentAlignment = Alignment.Center
                            ) {
                                SkipTrackGlyph(isNext = true, color = Color.White, modifier = Modifier.size(14.dp))
                            }
                        }
                    }

                    // Bottom Mini Title
                    Text(
                        text = displayTitle,
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(start = 8.dp, end = 8.dp, bottom = 6.dp)
                    )
                }
            }

            // Live Playback Progress Bar along Bottom Edge
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Color.White.copy(alpha = 0.2f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progressFraction)
                        .background(
                            Brush.horizontalGradient(listOf(palette.accentStart, palette.accentCyan))
                        )
                )
            }
        }
    }
}

private data class PlayerGestureGuideStep(
    val title: String,
    val badge: String,
    val description: String,
    val hint: String
)

/**
 * Interactive 5-Step Animated Gesture Walkthrough Overlay:
 * Visualizes Swipe Up (Fullscreen), Swipe Down (Floating Popup),
 * Double-Tap Left/Right (-10s/+10s), Portrait Scroll Resize (70% <-> 16:9),
 * and Center-Locked Pinch Zoom.
 */
@Composable
private fun PlayerGesturesGuideOverlay(
    palette: PlayerScreenPalette,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var currentStep by remember { mutableIntStateOf(0) }

    val steps = remember {
        listOf(
            PlayerGestureGuideStep(
                title = "Swipe Up for Fullscreen",
                badge = "GESTURE 1 OF 5",
                description = "Slide upward anywhere on the video canvas to switch smoothly into landscape fullscreen mode.",
                hint = "Swipe down while in fullscreen to return to portrait."
            ),
            PlayerGestureGuideStep(
                title = "Swipe Down for Popup Player",
                badge = "GESTURE 2 OF 5",
                description = "Slide downward on the video in portrait mode to float it as a movable mini popup inside the app.",
                hint = "Keep browsing, queuing downloads, or managing files while watching!"
            ),
            PlayerGestureGuideStep(
                title = "Double-Tap to Seek ±10s",
                badge = "GESTURE 3 OF 5",
                description = "Double-tap the left side of the video to rewind 10 seconds, or the right side to jump forward 10 seconds.",
                hint = "Tap repeatedly to stack -20s, -30s, or +20s, +30s."
            ),
            PlayerGestureGuideStep(
                title = "Smart Portrait Video Resize",
                badge = "GESTURE 4 OF 5",
                description = "Vertical Reels & Shorts open at 70% screen height. Scroll the playlist down to shrink to 16:9, or scroll back up to expand.",
                hint = "Works seamlessly across every portrait video in your playlist."
            ),
            PlayerGestureGuideStep(
                title = "Center-Locked Pinch Zoom",
                badge = "GESTURE 5 OF 5",
                description = "In fullscreen mode, pinch outward with two fingers to zoom up to 3.0x while keeping the frame locked to the center.",
                hint = "Tap the top zoom pill anytime to reset back to 1.0x."
            )
        )
    }

    val infinite = rememberInfiniteTransition(label = "gestureGuideAnim")
    val animPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1700, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "gesturePhase"
    )
    val pulsePhase by infinite.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gesturePulse"
    )

    val step = steps[currentStep]

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD9050814))
            .clickable(enabled = true, onClick = {})
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF10182B),
            border = BorderStroke(1.2.dp, palette.accentStart.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp)
                .shadow(24.dp, RoundedCornerShape(24.dp), ambientColor = palette.accentStart, spotColor = palette.accentStart)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header Row: Badge + Skip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = palette.accentStart.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, palette.accentStart.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = step.badge,
                            color = palette.accentCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    Text(
                        text = "Skip",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDismiss()
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                // Live Animated Gesture Demonstration Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(168.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.verticalGradient(listOf(Color(0xFF16223C), Color(0xFF0A1020)))
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                        val w = size.width
                        val h = size.height
                        val cx = w / 2f
                        val cy = h / 2f
                        val accent = palette.accentStart
                        val cyan = palette.accentCyan

                        when (currentStep) {
                            0 -> {
                                // Swipe Up -> Expanding Fullscreen Frame
                                val expand = animPhase
                                val frameW = w * (0.48f + 0.34f * expand)
                                val frameH = h * (0.50f + 0.36f * expand)
                                drawRoundRect(
                                    color = accent.copy(alpha = 0.22f),
                                    topLeft = Offset(cx - frameW / 2f, cy - frameH / 2f),
                                    size = Size(frameW, frameH),
                                    cornerRadius = CornerRadius(14f)
                                )
                                drawRoundRect(
                                    color = cyan.copy(alpha = 0.85f),
                                    topLeft = Offset(cx - frameW / 2f, cy - frameH / 2f),
                                    size = Size(frameW, frameH),
                                    cornerRadius = CornerRadius(14f),
                                    style = Stroke(width = 3f)
                                )
                                // Animated upward swipe finger + trail
                                val startY = h * 0.78f
                                val endY = h * 0.24f
                                val curY = startY + (endY - startY) * animPhase
                                drawLine(
                                    brush = Brush.verticalGradient(listOf(cyan, accent.copy(alpha = 0.1f))),
                                    start = Offset(cx, curY),
                                    end = Offset(cx, startY),
                                    strokeWidth = 7f,
                                    cap = StrokeCap.Round
                                )
                                // Up arrowhead
                                val arrow = Path().apply {
                                    moveTo(cx - 14f, curY + 14f)
                                    lineTo(cx, curY - 4f)
                                    lineTo(cx + 14f, curY + 14f)
                                }
                                drawPath(arrow, color = Color.White, style = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                drawCircle(color = cyan.copy(alpha = 0.35f), radius = 22f, center = Offset(cx, curY))
                                drawCircle(color = Color.White, radius = 10f, center = Offset(cx, curY))
                            }
                            1 -> {
                                // Swipe Down -> Shrinking into Floating Popup Card in Bottom-Right
                                val shrink = animPhase
                                val appW = w * 0.62f
                                val appH = h * 0.88f
                                val appLeft = cx - appW / 2f
                                val appTop = cy - appH / 2f
                                drawRoundRect(
                                    color = Color.White.copy(alpha = 0.08f),
                                    topLeft = Offset(appLeft, appTop),
                                    size = Size(appW, appH),
                                    cornerRadius = CornerRadius(14f),
                                    style = Stroke(width = 2.5f)
                                )
                                val cardW = appW * (0.90f - 0.44f * shrink)
                                val cardH = appH * (0.44f - 0.12f * shrink)
                                val cardLeft = appLeft + appW * 0.05f + (appW * 0.44f * shrink)
                                val cardTop = appTop + appH * 0.06f + (appH * 0.52f * shrink)
                                drawRoundRect(
                                    color = accent.copy(alpha = 0.32f),
                                    topLeft = Offset(cardLeft, cardTop),
                                    size = Size(cardW, cardH),
                                    cornerRadius = CornerRadius(12f)
                                )
                                drawRoundRect(
                                    color = cyan,
                                    topLeft = Offset(cardLeft, cardTop),
                                    size = Size(cardW, cardH),
                                    cornerRadius = CornerRadius(12f),
                                    style = Stroke(width = 3f)
                                )
                                // Downward finger trail
                                val startY = appTop + appH * 0.22f
                                val endY = appTop + appH * 0.72f
                                val curY = startY + (endY - startY) * animPhase
                                drawLine(
                                    color = cyan.copy(alpha = 0.75f),
                                    start = Offset(cx, startY),
                                    end = Offset(cx, curY),
                                    strokeWidth = 6f,
                                    cap = StrokeCap.Round
                                )
                                drawCircle(color = Color.White, radius = 9f, center = Offset(cx, curY))
                            }
                            2 -> {
                                // Double-Tap Left (-10s) & Right (+10s) Ripples
                                val isRight = animPhase >= 0.5f
                                val localP = if (isRight) (animPhase - 0.5f) * 2f else animPhase * 2f
                                val tapX = if (isRight) w * 0.74f else w * 0.26f

                                drawRoundRect(
                                    color = Color.White.copy(alpha = 0.08f),
                                    topLeft = Offset(w * 0.08f, h * 0.14f),
                                    size = Size(w * 0.84f, h * 0.72f),
                                    cornerRadius = CornerRadius(14f),
                                    style = Stroke(width = 2.5f)
                                )
                                // Ripple rings
                                drawCircle(
                                    color = cyan.copy(alpha = (1f - localP) * 0.65f),
                                    radius = 12f + 46f * localP,
                                    center = Offset(tapX, cy),
                                    style = Stroke(width = 3.5f)
                                )
                                drawCircle(
                                    color = accent.copy(alpha = (1f - localP) * 0.45f),
                                    radius = 8f + 26f * localP,
                                    center = Offset(tapX, cy)
                                )
                                drawCircle(
                                    color = Color.White,
                                    radius = 8f,
                                    center = Offset(tapX, cy)
                                )
                            }
                            3 -> {
                                // Portrait 70% <-> 16:9 Scroll Resize
                                val phoneW = w * 0.38f
                                val phoneH = h * 0.90f
                                val pLeft = cx - phoneW / 2f
                                val pTop = cy - phoneH / 2f
                                drawRoundRect(
                                    color = Color.White.copy(alpha = 0.10f),
                                    topLeft = Offset(pLeft, pTop),
                                    size = Size(phoneW, phoneH),
                                    cornerRadius = CornerRadius(16f),
                                    style = Stroke(width = 2.5f)
                                )
                                val collapse = if (animPhase < 0.5f) animPhase * 2f else (1f - animPhase) * 2f
                                val videoH = phoneH * (0.68f - 0.34f * collapse)
                                drawRoundRect(
                                    color = accent.copy(alpha = 0.35f),
                                    topLeft = Offset(pLeft + 6f, pTop + 6f),
                                    size = Size(phoneW - 12f, videoH),
                                    cornerRadius = CornerRadius(10f)
                                )
                                drawRoundRect(
                                    color = cyan,
                                    topLeft = Offset(pLeft + 6f, pTop + 6f),
                                    size = Size(phoneW - 12f, videoH),
                                    cornerRadius = CornerRadius(10f),
                                    style = Stroke(width = 2.5f)
                                )
                                // Playlist bars underneath
                                val listTop = pTop + 14f + videoH
                                if (listTop + 14f < pTop + phoneH - 8f) {
                                    drawRoundRect(
                                        color = Color.White.copy(alpha = 0.25f),
                                        topLeft = Offset(pLeft + 10f, listTop),
                                        size = Size(phoneW - 20f, 12f),
                                        cornerRadius = CornerRadius(6f)
                                    )
                                }
                                if (listTop + 32f < pTop + phoneH - 8f) {
                                    drawRoundRect(
                                        color = Color.White.copy(alpha = 0.18f),
                                        topLeft = Offset(pLeft + 10f, listTop + 18f),
                                        size = Size(phoneW - 28f, 12f),
                                        cornerRadius = CornerRadius(6f)
                                    )
                                }
                            }
                            else -> {
                                // Center-Locked Pinch Zoom
                                val scale = 0.55f + 0.32f * animPhase
                                val boxW = w * scale
                                val boxH = h * (scale * 0.86f)
                                drawRoundRect(
                                    color = accent.copy(alpha = 0.24f),
                                    topLeft = Offset(cx - boxW / 2f, cy - boxH / 2f),
                                    size = Size(boxW, boxH),
                                    cornerRadius = CornerRadius(14f)
                                )
                                drawRoundRect(
                                    color = cyan,
                                    topLeft = Offset(cx - boxW / 2f, cy - boxH / 2f),
                                    size = Size(boxW, boxH),
                                    cornerRadius = CornerRadius(14f),
                                    style = Stroke(width = 3f)
                                )
                                // Center lock crosshair
                                drawCircle(color = Color.White.copy(alpha = pulsePhase), radius = 5f, center = Offset(cx, cy))
                                // Two outward pinch fingers
                                val d = 20f + 42f * animPhase
                                drawCircle(color = cyan.copy(alpha = 0.4f), radius = 16f, center = Offset(cx - d, cy + d * 0.45f))
                                drawCircle(color = Color.White, radius = 8f, center = Offset(cx - d, cy + d * 0.45f))
                                drawCircle(color = cyan.copy(alpha = 0.4f), radius = 16f, center = Offset(cx + d, cy - d * 0.45f))
                                drawCircle(color = Color.White, radius = 8f, center = Offset(cx + d, cy - d * 0.45f))
                            }
                        }
                    }

                    // Overlay chip label for Double-Tap step
                    if (currentStep == 2) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 28.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("-10s", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                            Text("+10s", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }

                // Title & Description
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = step.title,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = step.description,
                        color = Color(0xFFCBD5E1),
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = step.hint,
                        color = palette.accentCyan,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                }

                // Animated Step Dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    steps.indices.forEach { idx ->
                        val active = idx == currentStep
                        val dotW by animateDpAsState(
                            targetValue = if (active) 22.dp else 7.dp,
                            animationSpec = tween(220),
                            label = "guideDot"
                        )
                        Box(
                            modifier = Modifier
                                .height(7.dp)
                                .width(dotW)
                                .clip(CircleShape)
                                .background(
                                    if (active) palette.accentCyan else Color.White.copy(alpha = 0.25f)
                                )
                                .clickable { currentStep = idx }
                        )
                    }
                }

                // Back / Next / Got It Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentStep > 0) {
                        OutlinedButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                currentStep -= 1
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Text("Back", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                    }

                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (currentStep < steps.lastIndex) {
                                currentStep += 1
                            } else {
                                onDismiss()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accentStart),
                        modifier = Modifier.weight(if (currentStep > 0) 1.4f else 1f).height(44.dp)
                    ) {
                        Text(
                            text = if (currentStep < steps.lastIndex) "Next Gesture" else "Got It!",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun VideoPlayerScreenPreview() {
    com.example.videodownloader.ui.theme.VideoDownloaderTheme {
        VideoPlayerScreen(
            video = TrendingVideo(
                id = "preview_1",
                title = "New Song 2026 | Tu Mera Hoke Bhi Nahi | High Quality Video",
                videoUrl = "https://youtu.be/sample",
                thumbnailUrl = "https://i.ytimg.com/vi/DFqdE_SHVws/hqdefault.jpg",
                channelName = "Dino Music World",
                channelAvatarUrl = "",
                viewsText = "4.2M views",
                durationText = "4:53",
                uploadedAgo = "1mo ago",
                category = "Music"
            ),
            onBack = {}
        )
    }
}
