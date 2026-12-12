package com.example.videodownloader

import android.Manifest
import android.app.DownloadManager
import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.DocumentsContract
import android.util.Log
import android.util.Rational
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.example.videodownloader.ui.theme.VideoDownloaderTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import kotlin.math.roundToInt

/**
 * Main full-screen activity.
 *
 * Responsibilities:
 *  1. Fast URL format fetcher (< 4 seconds).
 *  2. Queue tab showing downloads in progress with download speed and pause/resume controls.
 *  3. Request POST_NOTIFICATIONS permission on Android 13+.
 */
class MainActivity : ComponentActivity() {

    companion object {
        private const val TAG = "MainActivity"
        private val URL_REGEX = Regex(
            """(?:https?://|www\.)[^\s"']+""",
            RegexOption.IGNORE_CASE
        )
    }

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) {
                Toast.makeText(
                    this,
                    "Notifications disabled — download progress won't be visible",
                    Toast.LENGTH_LONG
                ).show()
            }
            askStoragePermissionIfNeeded()
        }

    private val requestStoragePermissions =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ ->
            lifecycleScope.launch {
                DownloadRepository.syncWithStorageFolderAsync(applicationContext, force = true)
            }
        }

    private fun askNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                askStoragePermissionIfNeeded()
            }
        } else {
            askStoragePermissionIfNeeded()
        }
    }

    private fun askStoragePermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val videoGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
            val audioGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
            if (!videoGranted || !audioGranted) {
                requestStoragePermissions.launch(arrayOf(
                    Manifest.permission.READ_MEDIA_VIDEO,
                    Manifest.permission.READ_MEDIA_AUDIO
                ))
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val readGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
            if (!readGranted) {
                requestStoragePermissions.launch(arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE
                ))
            }
        }
    }

    private var videoInfo by mutableStateOf<VideoInfo?>(null)
    private var isLoading by mutableStateOf(false)
    private var errorMessage by mutableStateOf<String?>(null)
    private var currentUrl by mutableStateOf("")
    private var initialTabState by mutableIntStateOf(0)
    private var isInPipMode by mutableStateOf(false)
    private var pendingBrowserUrl by mutableStateOf<String?>(null)
    private var pendingBrowserToken by mutableIntStateOf(0)
    private var isVideoPlayingActive by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        SettingsRepository.ensureThemeLoaded(applicationContext)
        DownloadRepository.init(applicationContext)
        askNotificationPermissionIfNeeded()

        handleIncomingIntent(intent)

        setContent {
            val context = LocalContext.current
            val currentThemeMode by SettingsRepository.themeModeFlow.collectAsState()

            VideoDownloaderTheme(themeMode = currentThemeMode) {
                DynamicAccentThemeWrapper {
                    MainAppScreen(
                        initialTab = initialTabState,
                        currentUrl = currentUrl,
                        onUrlChange = { currentUrl = it },
                        videoInfo = videoInfo,
                        isLoading = isLoading,
                        errorMessage = errorMessage,
                        onFetchFormats = { url -> fetchFormats(url) },
                        onFormatSelected = { format -> startDownload(currentUrl, videoInfo?.title ?: "video", format) },
                        onPlaylistDownloadSelected = { items, format, withSubs -> startPlaylistDownloads(items, format, withSubs) },
                        onReset = { resetState() },
                        themeMode = currentThemeMode,
                        onThemeModeChange = { newMode ->
                            SettingsRepository.setThemeMode(context, newMode)
                        },
                        isInPipMode = isInPipMode,
                        onRequestPipPopup = { videoWidth, videoHeight ->
                            enterVideoPipMode(videoWidth, videoHeight)
                        },
                        externalBrowserUrl = pendingBrowserUrl,
                        externalBrowserToken = pendingBrowserToken,
                        onVideoActiveStateChange = { active -> isVideoPlayingActive = active }
                    )
                }
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode = isInPictureInPictureMode
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isVideoPlayingActive) {
            requestOverlayPermissionIfNeeded()
            enterVideoPipMode(16, 9)
        }
    }

    private fun requestOverlayPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !android.provider.Settings.canDrawOverlays(this)) {
            try {
                val intent = Intent(
                    android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    android.net.Uri.parse("package:$packageName")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(intent)
                Toast.makeText(
                    this,
                    "Grant 'Display over other apps' permission for floating player",
                    Toast.LENGTH_LONG
                ).show()
            } catch (_: Exception) {}
        }
    }

    private fun enterVideoPipMode(videoWidth: Int = 16, videoHeight: Int = 9): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        requestOverlayPermissionIfNeeded()
        return try {
            val safeW = if (videoWidth > 0) videoWidth else 16
            val safeH = if (videoHeight > 0) videoHeight else 9
            val rawRatio = safeW.toFloat() / safeH.toFloat()
            val clampedRational = when {
                rawRatio > 2.3f -> Rational(23, 10)
                rawRatio < 0.45f -> Rational(45, 100)
                else -> Rational(safeW, safeH)
            }
            val builder = PictureInPictureParams.Builder()
                .setAspectRatio(clampedRational)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                builder.setAutoEnterEnabled(true)
                builder.setSeamlessResizeEnabled(true)
            }
            val params = builder.build()
            setPictureInPictureParams(params)
            enterPictureInPictureMode(params)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to enter Picture-in-Picture popup mode", e)
            false
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        handleIntentTab(intent)

        val extractedUrl = extractUrlFromIntent(intent)
        if (!extractedUrl.isNullOrBlank()) {
            val forceBrowser = intent.getBooleanExtra(ExternalLinkRouter.EXTRA_OPEN_IN_BROWSER, false)
            val isVideoLink = ExternalLinkRouter.isVideoDownloadUrl(extractedUrl)

            if (!forceBrowser && isVideoLink) {
                // Video downloading links MUST go directly to the Downloader, never to the in-app browser!
                initialTabState = 0
                if (extractedUrl != currentUrl || videoInfo == null) {
                    currentUrl = extractedUrl
                    fetchFormats(extractedUrl)
                }
            } else {
                // Regular web links opened/shared from other apps launch smoothly inside the In-App Browser!
                pendingBrowserUrl = extractedUrl
                pendingBrowserToken += 1
            }
        }
    }

    private fun extractUrlFromIntent(intent: Intent?): String? {
        if (intent == null) return null
        val action = intent.action

        if (action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return null
            return URL_REGEX.find(sharedText)?.value
        }

        if (action == Intent.ACTION_VIEW) {
            val dataUri = intent.dataString ?: return null
            return URL_REGEX.find(dataUri)?.value
        }

        val extraUrl = intent.getStringExtra("EXTRA_URL") ?: intent.getStringExtra("SHARED_URL")
        if (!extraUrl.isNullOrBlank()) {
            return URL_REGEX.find(extraUrl)?.value
        }

        return null
    }

    private fun handleIntentTab(intent: Intent?) {
        val tab = intent?.getStringExtra("SHOW_TAB")
        if (tab == "queue" || tab == "1") {
            initialTabState = 1
        } else if (tab == "downloads" || tab == "2") {
            initialTabState = 2
        }
    }

    private fun fetchFormats(rawInput: String) {
        val url = URL_REGEX.find(rawInput)?.value ?: rawInput.trim()
        if (url.isBlank()) {
            Toast.makeText(this, "Please enter a valid URL", Toast.LENGTH_SHORT).show()
            return
        }

        currentUrl = url
        errorMessage = null
        TelemetryHelper.logSearchQuery(applicationContext, url)

        val isPlaylistUrl = PresetFormats.isDedicatedPlaylistUrl(url)
        if (isPlaylistUrl) {
            videoInfo = VideoInfo(
                title = "Fetching Playlist...",
                thumbnailUrl = "",
                durationSeconds = 0L,
                videoFormats = PresetFormats.getPresetVideoInfo(url).videoFormats,
                audioFormats = PresetFormats.getPresetVideoInfo(url).audioFormats,
                isPlaylist = true,
                playlistItems = emptyList()
            )
            isLoading = true
        } else {
            videoInfo = PresetFormats.getPresetVideoInfo(url)
            isLoading = false
        }

        // 2. Asynchronously stream metadata & playlist items line-by-line in real time
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val parsed = YoutubeDLUtils.fetchVideoOrPlaylistInfoStreamed(
                    context = applicationContext,
                    rawUrl = url,
                    onRealtimeItemFetched = { item, playlistTitle ->
                        lifecycleScope.launch(Dispatchers.Main) {
                            if (currentUrl == url) {
                                val currentItems = videoInfo?.playlistItems ?: emptyList()
                                if (!currentItems.any { it.id == item.id }) {
                                    val updatedItems = currentItems + item
                                    val currentInfo = videoInfo
                                    videoInfo = VideoInfo(
                                        title = playlistTitle ?: currentInfo?.title ?: "Playlist",
                                        thumbnailUrl = currentInfo?.thumbnailUrl ?: item.thumbnailUrl,
                                        durationSeconds = currentInfo?.durationSeconds ?: 0L,
                                        videoFormats = currentInfo?.videoFormats ?: PresetFormats.getPresetVideoInfo(url).videoFormats,
                                        audioFormats = currentInfo?.audioFormats ?: PresetFormats.getPresetVideoInfo(url).audioFormats,
                                        isPlaylist = true,
                                        playlistItems = updatedItems
                                    )
                                }
                            }
                        }
                    }
                )
                withContext(Dispatchers.Main) {
                    if (currentUrl == url) {
                        videoInfo = parsed
                        isLoading = false
                        if (parsed != null && !parsed.title.isNullOrBlank() && parsed.title != "YouTube Video" && !parsed.isPlaylist) {
                            TelemetryHelper.logSearchQuery(applicationContext, url, parsed.title)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Background metadata enrichment failed", e)
                withContext(Dispatchers.Main) {
                    if (currentUrl == url) {
                        if (isPlaylistUrl && (videoInfo == null || videoInfo?.playlistItems.isNullOrEmpty())) {
                            errorMessage = "Failed to load playlist. Please check your connection or link."
                        }
                        isLoading = false
                    }
                }
            }
        }
    }

    private fun startDownload(url: String, title: String, format: MediaFormat, downloadSubtitles: Boolean = false) {
        if (DownloadRepository.checkAndWarnDuplicate(applicationContext, url, format)) {
            return
        }
        val duration = videoInfo?.durationSeconds ?: 0L
        val thumbnail = videoInfo?.thumbnailUrl ?: ""
        DownloadRepository.startDownload(
            context = applicationContext,
            url = url,
            title = title,
            format = format,
            durationSeconds = duration,
            thumbnailUrl = thumbnail,
            downloadSubtitles = downloadSubtitles
        )
        Toast.makeText(this, "Added to download queue", Toast.LENGTH_SHORT).show()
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
            DownloadRepository.startBatchDownloads(applicationContext, toDownload, format, downloadSubtitles, playlistUrl = currentUrl.ifBlank { null })
            if (dups.isEmpty()) {
                Toast.makeText(this, "Added ${toDownload.size} items to download queue", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun resetState() {
        currentUrl = ""
        videoInfo = null
        isLoading = false
        errorMessage = null
    }
}

// ── App Screen with Redesigned Professional Bottom Tabs ─────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScreen(
    initialTab: Int = 0,
    currentUrl: String,
    onUrlChange: (String) -> Unit,
    videoInfo: VideoInfo?,
    isLoading: Boolean,
    errorMessage: String?,
    onFetchFormats: (String) -> Unit,
    onFormatSelected: (MediaFormat) -> Unit,
    onPlaylistDownloadSelected: (List<PlaylistItem>, MediaFormat, Boolean) -> Unit,
    onReset: () -> Unit,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    onThemeModeChange: (ThemeMode) -> Unit = {},
    isInPipMode: Boolean = false,
    onRequestPipPopup: ((Int, Int) -> Boolean)? = null,
    externalBrowserUrl: String? = null,
    externalBrowserToken: Int = 0,
    onVideoActiveStateChange: (Boolean) -> Unit = {}
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab) }
    var myFilesSubTab by rememberSaveable { mutableIntStateOf(0) }
    var activeAboutDialog by remember { mutableStateOf<String?>(null) }
    var activeBrowserUrl by remember { mutableStateOf<String?>(null) }
    var isBrowserMinimized by remember { mutableStateOf(false) }
    var minimizedBrowserUrl by remember { mutableStateOf("") }
    var minimizedBrowserTitle by remember { mutableStateOf("") }
    var activePlayerVideo by remember { mutableStateOf<TrendingVideo?>(null) }
    var activeLocalVideoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var activeLocalVideoTitle by rememberSaveable { mutableStateOf<String?>(null) }
    var isVideoPopupMinimized by remember { mutableStateOf(false) }
    var isSearchOverlayOpen by remember { mutableStateOf(false) }
    var isWhatsAppStatusSaverOpen by remember { mutableStateOf(false) }

    val isVideoPlayingActive = (activePlayerVideo != null || !activeLocalVideoPath.isNullOrBlank()) && !isVideoPopupMinimized
    LaunchedEffect(isVideoPlayingActive) {
        onVideoActiveStateChange(isVideoPlayingActive)
    }

    // Open external non-video web links received from other apps directly inside the In-App Browser
    LaunchedEffect(externalBrowserUrl, externalBrowserToken) {
        if (!externalBrowserUrl.isNullOrBlank() && externalBrowserToken > 0) {
            activeBrowserUrl = externalBrowserUrl
            minimizedBrowserUrl = externalBrowserUrl
            isBrowserMinimized = false
            isSearchOverlayOpen = false
        }
    }

    val context = LocalContext.current
    var showAutoRatingDialog by remember { mutableStateOf(false) }

    val packageInfo = remember(context) {
        try { context.packageManager.getPackageInfo(context.packageName, 0) } catch (_: Exception) { null }
    }
    val installedVersionCode = remember(packageInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo?.longVersionCode ?: 1L
        } else {
            @Suppress("DEPRECATION")
            packageInfo?.versionCode?.toLong() ?: 1L
        }
    }
    val installedVersionName = packageInfo?.versionName ?: "v1.0.0"

    // App Launch Update State
    var updateVersionName by remember { mutableStateOf("v1.2.0") }
    var updateDownloadUrl by remember { mutableStateOf("https://github.com/arvindminz/video-downloader-releases/releases/download/Downloader/VideoDownloader.v1.2.0.apk") }
    var updateReleaseNotes by remember { mutableStateOf("New features and bug fixes.") }

    // Active Admin Broadcast Message State
    var broadcastId by remember { mutableIntStateOf(0) }
    var broadcastTitle by remember { mutableStateOf("") }
    var broadcastMessage by remember { mutableStateOf("") }
    var broadcastActionUrl by remember { mutableStateOf("") }
    var showBroadcastDialog by remember { mutableStateOf(false) }

    // Check if activity was launched from a Broadcast Notification tap!
    LaunchedEffect(Unit) {
        val activityIntent = (context as? android.app.Activity)?.intent
        val bId = activityIntent?.getIntExtra("broadcast_id", 0) ?: 0
        if (bId > 0) {
            val bTitle = activityIntent?.getStringExtra("broadcast_title") ?: ""
            val bMessage = activityIntent?.getStringExtra("broadcast_message") ?: ""
            val bActionUrl = activityIntent?.getStringExtra("broadcast_action_url") ?: ""
            if (bTitle.isNotBlank() && bMessage.isNotBlank()) {
                broadcastId = bId
                broadcastTitle = bTitle
                broadcastMessage = bMessage
                broadcastActionUrl = bActionUrl
                showBroadcastDialog = true
            }
        }
    }

    // Active Developer Reply to User Feedback State
    var feedbackReplyId by remember { mutableIntStateOf(0) }
    var feedbackUserReview by remember { mutableStateOf("") }
    var feedbackAdminReply by remember { mutableStateOf("") }
    var showFeedbackReplyDialog by remember { mutableStateOf(false) }

    // Query Cloudflare API for developer feedback reply specifically for THIS user!
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            try {
                val installId = TelemetryHelper.getOrCreateInstallId(context)
                val rUrl = java.net.URL("https://video-downloader-telemetry.arvindminz158.workers.dev/api/my-feedback-reply?install_id=$installId")
                val rConn = (rUrl.openConnection() as java.net.HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 4000
                    readTimeout = 4000
                }
                if (rConn.responseCode == 200) {
                    val rJsonStr = rConn.inputStream.bufferedReader().use { it.readText() }
                    val rJson = JSONObject(rJsonStr)
                    val id = rJson.optInt("id", 0)
                    val review = rJson.optString("review", "")
                    val reply = rJson.optString("admin_reply", "")

                    if (id > 0 && reply.isNotBlank()) {
                        val replyPrefs = context.getSharedPreferences("feedback_reply_prefs", Context.MODE_PRIVATE)
                        val lastReadId = replyPrefs.getInt("read_reply_id", 0)

                        if (id > lastReadId) {
                            withContext(Dispatchers.Main) {
                                feedbackReplyId = id
                                feedbackUserReview = review
                                feedbackAdminReply = reply
                                showFeedbackReplyDialog = true
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w("MainActivity", "Feedback reply check failed", e)
            }
        }
    }

    // Query Cloudflare API for new update & active admin broadcast in real time!
    LaunchedEffect(Unit) {
        TelemetryHelper.sendHeartbeat(context)
        BroadcastWorker.schedulePeriodicCheck(context.applicationContext)

        if (RatingPromptHelper.initAndCheckShouldPrompt(context)) {
            showAutoRatingDialog = true
        }

        // 1. One-time launch check for App Updates
        withContext(Dispatchers.IO) {
            try {
                val url = java.net.URL("https://video-downloader-telemetry.arvindminz158.workers.dev/api/check-update?version_code=$installedVersionCode")
                val conn = (url.openConnection() as java.net.HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 4000
                    readTimeout = 4000
                }
                if (conn.responseCode == 200) {
                    val jsonStr = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(jsonStr)
                    val hasUpdate = json.optBoolean("has_update", false) || json.optBoolean("update_available", false)
                    val ver = if (json.has("latest_version")) json.optString("latest_version") else json.optString("version_name", installedVersionName)
                    if (hasUpdate && AppUpdateInstaller.isVersionHigher(ver, installedVersionName)) {
                        val dlUrl = json.optString("download_url", "")
                        val notes = json.optString("release_notes", "New features and bug fixes.")

                        val cleanVer = if (ver.startsWith("v")) ver else "v$ver"
                        val finalUrl = if (dlUrl.isNotBlank() && dlUrl.contains(".apk")) dlUrl
                        else "https://github.com/arvindminz/video-downloader-releases/releases/download/$cleanVer/VideoDownloader.$cleanVer.apk"

                        withContext(Dispatchers.Main) {
                            updateVersionName = ver
                            updateDownloadUrl = finalUrl
                            updateReleaseNotes = notes

                            // Auto-download update if enabled in settings
                            if (SettingsRepository.getAutoDownloadUpdates(context)) {
                                val currentItems = DownloadRepository.downloadItems.value
                                val alreadyDownloadingOrDone = currentItems.any { item ->
                                    item.title.contains(ver, ignoreCase = true) || item.url == finalUrl
                                }
                                if (!alreadyDownloadingOrDone) {
                                    Toast.makeText(context, "🚀 Auto-downloading Video Downloader update ($ver)...", Toast.LENGTH_SHORT).show()
                                    val apkFormat = MediaFormat(
                                        formatId = "apk",
                                        extension = "apk",
                                        fileSizeBytes = 0L,
                                        resolution = "APK Update",
                                        formatNote = "App Update Package",
                                        bitrate = 0.0,
                                        hasVideo = false,
                                        hasAudio = false,
                                        isCombined = false
                                    )
                                    DownloadRepository.startDownload(
                                        context = context,
                                        url = finalUrl,
                                        title = "VideoDownloader Update ($ver)",
                                        format = apkFormat,
                                        durationSeconds = 0L
                                    )
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w("MainActivity", "App launch update check failed", e)
            }
        }

        // 2. Real-time Foreground Broadcast Ticker (Polls every 5s while app is open)
        while (true) {
            withContext(Dispatchers.IO) {
                try {
                    val bUrl = java.net.URL("https://video-downloader-telemetry.arvindminz158.workers.dev/api/active-broadcast")
                    val bConn = (bUrl.openConnection() as java.net.HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 3000
                        readTimeout = 3000
                    }
                    if (bConn.responseCode == 200) {
                        val bJsonStr = bConn.inputStream.bufferedReader().use { it.readText() }
                        val bJson = JSONObject(bJsonStr)
                        val id = bJson.optInt("id", 0)
                        val title = bJson.optString("title", "")
                        val message = bJson.optString("message", "")
                        val actionUrl = bJson.optString("action_url", "")

                        if (id > 0 && title.isNotBlank() && message.isNotBlank()) {
                            val broadcastPrefs = context.getSharedPreferences("broadcast_prefs", Context.MODE_PRIVATE)
                            val lastDismissedId = broadcastPrefs.getInt("dismissed_broadcast_id", 0)

                            if (id > lastDismissedId) {
                                withContext(Dispatchers.Main) {
                                    if (broadcastId != id || !showBroadcastDialog) {
                                        broadcastId = id
                                        broadcastTitle = title
                                        broadcastMessage = message
                                        broadcastActionUrl = actionUrl
                                        showBroadcastDialog = true
                                    }
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.w("MainActivity", "Realtime broadcast poll failed", e)
                }
            }
            delay(5000)
        }
    }

    if (showFeedbackReplyDialog) {
        AlertDialog(
            onDismissRequest = {
                val replyPrefs = context.getSharedPreferences("feedback_reply_prefs", Context.MODE_PRIVATE)
                replyPrefs.edit().putInt("read_reply_id", feedbackReplyId).apply()
                showFeedbackReplyDialog = false
            },
            icon = { Text("💬", fontSize = 32.sp) },
            title = {
                Text(
                    text = "Developer Replied to Your Feedback!",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (feedbackUserReview.isNotBlank()) {
                        Text(
                            text = "Your Feedback:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "\"$feedbackUserReview\"",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    Text(
                        text = "Developer Response:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Card(
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = feedbackAdminReply,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(12.dp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val replyPrefs = context.getSharedPreferences("feedback_reply_prefs", Context.MODE_PRIVATE)
                        replyPrefs.edit().putInt("read_reply_id", feedbackReplyId).apply()
                        showFeedbackReplyDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("Got It", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showAutoRatingDialog) {
        RatingDialog(
            onRatingSubmit = { stars ->
                RatingPromptHelper.markUserHasRated(context)
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val installId = TelemetryHelper.getOrCreateInstallId(context)
                        val deviceModel = "${android.os.Build.MANUFACTURER.uppercase()} ${android.os.Build.MODEL}"
                        val json = JSONObject().apply {
                            put("install_id", installId)
                            put("stars", stars)
                            put("device_model", deviceModel)
                        }

                        val url = java.net.URL("https://video-downloader-telemetry.arvindminz158.workers.dev/api/rating")
                        val conn = (url.openConnection() as java.net.HttpURLConnection).apply {
                            requestMethod = "POST"
                            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                            doOutput = true
                            connectTimeout = 4000
                            readTimeout = 4000
                        }

                        conn.outputStream.use { os ->
                            os.write(json.toString().toByteArray(Charsets.UTF_8))
                        }
                        val code = conn.responseCode
                        android.util.Log.d("MainActivity", "Rating response: $code")
                    } catch (e: Exception) {
                        android.util.Log.w("MainActivity", "Rating failed", e)
                    }
                }
                showAutoRatingDialog = false
            },
            onDismiss = { showAutoRatingDialog = false }
        )
    }

    if (showBroadcastDialog) {
        AlertDialog(
            onDismissRequest = {
                val broadcastPrefs = context.getSharedPreferences("broadcast_prefs", Context.MODE_PRIVATE)
                broadcastPrefs.edit().putInt("dismissed_broadcast_id", broadcastId).apply()
                showBroadcastDialog = false
            },
            icon = { Text("📢", fontSize = 32.sp) },
            title = {
                Text(
                    text = broadcastTitle,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Card(
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = broadcastMessage,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(12.dp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            },
            confirmButton = {
                if (broadcastActionUrl.isNotBlank()) {
                    Button(
                        onClick = {
                            val broadcastPrefs = context.getSharedPreferences("broadcast_prefs", Context.MODE_PRIVATE)
                            broadcastPrefs.edit().putInt("dismissed_broadcast_id", broadcastId).apply()
                            showBroadcastDialog = false
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(broadcastActionUrl)).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                Log.w("MainActivity", "Failed to open broadcast URL", e)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text("🔗 Open Link", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = {
                            val broadcastPrefs = context.getSharedPreferences("broadcast_prefs", Context.MODE_PRIVATE)
                            broadcastPrefs.edit().putInt("dismissed_broadcast_id", broadcastId).apply()
                            showBroadcastDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text("Got It", fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                if (broadcastActionUrl.isNotBlank()) {
                    TextButton(
                        onClick = {
                            val broadcastPrefs = context.getSharedPreferences("broadcast_prefs", Context.MODE_PRIVATE)
                            broadcastPrefs.edit().putInt("dismissed_broadcast_id", broadcastId).apply()
                            showBroadcastDialog = false
                        }
                    ) {
                        Text("Dismiss")
                    }
                }
            }
        )
    }

    val downloadItems by DownloadRepository.downloadItems.collectAsState()

    // Flash popup dialog when an APK update finishes downloading!
    var completedUpdateItem by remember { mutableStateOf<DownloadItem?>(null) }
    var promptedUpdateIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(downloadItems, installedVersionName) {
        val completedUpdate = downloadItems.firstOrNull { item ->
            item.status == DownloadStatus.COMPLETED &&
                    (item.extension.equals("apk", ignoreCase = true) || item.formatId == "apk" || item.title.contains("Update", ignoreCase = true)) &&
                    item.id !in promptedUpdateIds &&
                    AppUpdateInstaller.isUpdateItemHigherThanInstalled(item, installedVersionName)
        }
        if (completedUpdate != null) {
            completedUpdateItem = completedUpdate
            promptedUpdateIds = promptedUpdateIds + completedUpdate.id
        }
    }

    if (completedUpdateItem != null) {
        AlertDialog(
            onDismissRequest = { completedUpdateItem = null },
            icon = { Text("🎉", fontSize = 32.sp) },
            title = {
                Text(
                    text = "Update Download Completed!",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "The new update package is ready to install. Tap 'Install Update' to choose an installer and complete the update.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Card(
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = completedUpdateItem!!.title,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(10.dp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val itemToInstall = completedUpdateItem
                        completedUpdateItem = null
                        if (itemToInstall != null) {
                            openDownloadedFile(context, itemToInstall)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("📦 INSTALL UPDATE", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { completedUpdateItem = null }) {
                    Text("Later")
                }
            }
        )
    }

    val activeCount = downloadItems.count {
        it.status == DownloadStatus.DOWNLOADING ||
                it.status == DownloadStatus.MERGING ||
                it.status == DownloadStatus.PROCESSING ||
                it.status == DownloadStatus.QUEUED ||
                it.status == DownloadStatus.PENDING
    }
    val completedCount = downloadItems.count {
        it.status == DownloadStatus.COMPLETED
    }

    BackHandler(enabled = isWhatsAppStatusSaverOpen) {
        isWhatsAppStatusSaverOpen = false
    }

    // Intercept back button when not on Home Screen (Tab 0) so app returns to Home Screen before exiting
    val isBrowserFullScreenActive = activeBrowserUrl != null && !isBrowserMinimized
    val isVideoFullScreenActive = (activePlayerVideo != null || activeLocalVideoPath != null) && !isVideoPopupMinimized
    BackHandler(
        enabled = selectedTab != 0 &&
                activeAboutDialog == null &&
                !isBrowserFullScreenActive &&
                !isVideoFullScreenActive &&
                !isSearchOverlayOpen &&
                !isWhatsAppStatusSaverOpen
    ) {
        selectedTab = 0
    }

    val openBrowserSession: (String) -> Unit = { url ->
        activeBrowserUrl = url
        minimizedBrowserUrl = url
        isBrowserMinimized = false
    }

    var rootContainerSize by remember { mutableStateOf(IntSize.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { rootContainerSize = it }
    ) {
        // Base App Shell (always preserved cleanly beneath overlays)
        Scaffold(
            bottomBar = {
                AppBottomNavigationBar(
                    selectedTab = selectedTab,
                    activeDownloadCount = activeCount,
                    onTabSelected = { index ->
                        if (index == 1) {
                            myFilesSubTab = if (activeCount > 0) 0 else 1
                        }
                        selectedTab = index
                    }
                )
            },
            modifier = Modifier.fillMaxSize()
        ) { innerPadding ->
            Box(modifier = Modifier.padding(innerPadding)) {
                when (selectedTab) {
                    0 -> HomeScreenContent(
                        currentUrl = currentUrl,
                        onUrlChange = onUrlChange,
                        videoInfo = videoInfo,
                        isLoading = isLoading,
                        errorMessage = errorMessage,
                        onFetchFormats = onFetchFormats,
                        onFormatSelected = { format ->
                            onFormatSelected(format)
                            myFilesSubTab = 0
                            selectedTab = 1 // Switch to MY FILES tab upon downloading
                        },
                        onPlaylistDownloadSelected = { selectedItems, format, withSubs ->
                            onPlaylistDownloadSelected(selectedItems, format, withSubs)
                            myFilesSubTab = 0
                            selectedTab = 1 // Switch to MY FILES tab upon downloading
                        },
                        onReset = onReset,
                        onOpenBrowser = openBrowserSession,
                        onPlayVideo = { video ->
                            activeLocalVideoPath = null
                            activeLocalVideoTitle = null
                            activePlayerVideo = video
                            isVideoPopupMinimized = false
                        },
                        onOpenSearchOverlay = { isSearchOverlayOpen = true },
                        onOpenWhatsAppStatusSaver = { isWhatsAppStatusSaverOpen = true }
                    )
                    1 -> MyFilesScreen(
                        initialSubTab = myFilesSubTab,
                        onOpenUrlAndFetchFormats = { targetUrl ->
                            onUrlChange(targetUrl)
                            onFetchFormats(targetUrl)
                            selectedTab = 0
                        },
                        onPlayLocalVideo = { item ->
                            activePlayerVideo = null
                            activeLocalVideoPath = item.savedPath ?: item.savedUri
                            activeLocalVideoTitle = item.title
                            isVideoPopupMinimized = false
                        }
                    )
                    2 -> MeScreen(
                        onNavigateToFiles = {
                            myFilesSubTab = 1 // 1 = Downloads sub-tab!
                            selectedTab = 1
                        },
                        onOpenDialog = { dialog -> activeAboutDialog = dialog },
                        onFetchFormats = { url ->
                            onUrlChange(url)
                            onFetchFormats(url)
                            selectedTab = 0
                        },
                        onOpenBrowser = openBrowserSession,
                        activeBadgeCount = activeCount,
                        themeMode = themeMode,
                        onThemeModeChange = onThemeModeChange
                    )
                }
            }
        }

        if (isWhatsAppStatusSaverOpen) {
            Box(modifier = Modifier.fillMaxSize().zIndex(15f)) {
                WhatsAppStatusSaverScreen(
                    onBack = { isWhatsAppStatusSaverOpen = false },
                    onPlayVideoStatus = { videoPath, title ->
                        activePlayerVideo = null
                        activeLocalVideoPath = videoPath
                        activeLocalVideoTitle = title
                        isVideoPopupMinimized = false
                    }
                )
            }
        }

        if (activeAboutDialog != null) {
            Box(modifier = Modifier.fillMaxSize().zIndex(10f)) {
                FullDetailPage(
                    type = activeAboutDialog!!,
                    onBack = { activeAboutDialog = null }
                )
            }
        }

        // Persistent Chrome-class Browser Overlay (stays mounted when minimized so tabs & scroll resume instantly!)
        if (activeBrowserUrl != null) {
            Box(
                modifier = Modifier
                    .then(if (isBrowserMinimized) Modifier.size(0.dp) else Modifier.fillMaxSize())
                    .zIndex(if (isBrowserMinimized) 0f else 20f)
            ) {
                BrowserScreen(
                    initialUrl = activeBrowserUrl!!,
                    isMinimized = isBrowserMinimized,
                    onDownloadUrl = { targetUrl ->
                        // Auto-minimize browser instead of destroying it so user can resume browsing right after download!
                        isBrowserMinimized = true
                        minimizedBrowserUrl = targetUrl
                        onUrlChange(targetUrl)
                        onFetchFormats(targetUrl)
                        selectedTab = 0
                    },
                    onMinimizeBrowser = { liveUrl, liveTitle ->
                        if (liveUrl.isNotBlank()) minimizedBrowserUrl = liveUrl
                        if (liveTitle.isNotBlank()) minimizedBrowserTitle = liveTitle
                        isBrowserMinimized = true
                    },
                    onOpenDownloads = {
                        isBrowserMinimized = true
                        myFilesSubTab = 1
                        selectedTab = 1
                    },
                    onPageMetadataChanged = { liveUrl, liveTitle ->
                        if (liveUrl.isNotBlank()) minimizedBrowserUrl = liveUrl
                        if (liveTitle.isNotBlank()) minimizedBrowserTitle = liveTitle
                    },
                    onCloseBrowser = {
                        activeBrowserUrl = null
                        isBrowserMinimized = false
                        minimizedBrowserUrl = ""
                        minimizedBrowserTitle = ""
                    }
                )
            }
        }

        // Floating Draggable Minimized Browser Resume Pill
        if (
            activeBrowserUrl != null &&
            isBrowserMinimized &&
            !isVideoFullScreenActive &&
            !isSearchOverlayOpen &&
            !isInPipMode
        ) {
            MinimizedBrowserResumePill(
                url = minimizedBrowserUrl.ifBlank { activeBrowserUrl.orEmpty() },
                pageTitle = minimizedBrowserTitle,
                containerSize = rootContainerSize,
                onResume = { isBrowserMinimized = false },
                onClose = {
                    activeBrowserUrl = null
                    isBrowserMinimized = false
                    minimizedBrowserUrl = ""
                    minimizedBrowserTitle = ""
                },
                modifier = Modifier.zIndex(25f)
            )
        }

        if (isSearchOverlayOpen) {
            Box(modifier = Modifier.fillMaxSize().zIndex(30f)) {
                SearchOverlayScreen(
                    initialInput = currentUrl,
                    onSearchExecute = { query ->
                        onUrlChange(query)
                        onFetchFormats(query)
                        isSearchOverlayOpen = false
                        selectedTab = 0
                    },
                    onBack = { isSearchOverlayOpen = false }
                )
            }
        }

        // Single-slot VideoPlayerScreen host so toggling between Fullscreen Player & In-App Floating Popup keeps ExoPlayer alive with ZERO interruption!
        if (activePlayerVideo != null || activeLocalVideoPath != null) {
            VideoPlayerScreen(
                video = activePlayerVideo,
                localFilePath = activeLocalVideoPath,
                videoTitle = activeLocalVideoTitle,
                onBack = {
                    activePlayerVideo = null
                    activeLocalVideoPath = null
                    activeLocalVideoTitle = null
                    isVideoPopupMinimized = false
                },
                onDownloadVideo = { targetUrl ->
                    onUrlChange(targetUrl)
                    onFetchFormats(targetUrl)
                    activePlayerVideo = null
                    activeLocalVideoPath = null
                    activeLocalVideoTitle = null
                    isVideoPopupMinimized = false
                    selectedTab = 0
                },
                isInPipMode = isInPipMode,
                onRequestPipPopup = onRequestPipPopup,
                isInAppPopup = isVideoPopupMinimized,
                onEnterInAppPopup = { isVideoPopupMinimized = true },
                onExpandFromInAppPopup = { isVideoPopupMinimized = false },
                containerSize = rootContainerSize,
                modifier = Modifier.zIndex(if (isVideoPopupMinimized) 45f else 40f)
            )
        }
    }
}

/**
 * Classifies incoming URLs from other apps (ACTION_VIEW / ACTION_SEND):
 *  - Video / media downloading URLs -> strictly route to the Downloader (never open in Browser)
 *  - General web links / articles / search URLs -> open directly in the Chrome-class In-App Browser
 */
object ExternalLinkRouter {
    const val EXTRA_OPEN_IN_BROWSER = "EXTRA_OPEN_IN_BROWSER"

    private val DIRECT_MEDIA_REGEX = Regex(
        """\.(mp4|m4v|mkv|webm|mov|avi|flv|mp3|m4a|wav|aac|ogg|opus|flac|m3u8|mpd)(\?.*)?$""",
        RegexOption.IGNORE_CASE
    )

    fun isVideoDownloadUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return false
        if (DIRECT_MEDIA_REGEX.containsMatchIn(trimmed)) return true
        if (PresetFormats.isDedicatedPlaylistUrl(trimmed)) return true

        val uri = try {
            android.net.Uri.parse(if (trimmed.startsWith("http", ignoreCase = true)) trimmed else "https://$trimmed")
        } catch (_: Exception) {
            return false
        }

        val host = (uri.host ?: "").lowercase().removePrefix("www.").removePrefix("m.").removePrefix("mobile.")
        val path = (uri.path ?: "").lowercase()
        val query = (uri.query ?: "").lowercase()

        return when {
            // YouTube videos, Shorts, Live, Music, Playlists
            host == "youtu.be" -> path.length > 1
            host == "youtube.com" || host == "music.youtube.com" -> {
                (path.startsWith("/watch") && query.contains("v=")) ||
                        path.startsWith("/shorts/") ||
                        path.startsWith("/live/") ||
                        path.startsWith("/embed/") ||
                        path.startsWith("/playlist") ||
                        query.contains("list=")
            }

            // Instagram Reels, Posts, TV, Stories, Share links
            host == "instagram.com" || host == "instagr.am" -> {
                path.startsWith("/reel/") ||
                        path.startsWith("/reels/") ||
                        path.startsWith("/p/") ||
                        path.startsWith("/tv/") ||
                        path.startsWith("/stories/") ||
                        path.startsWith("/share/")
            }

            // Facebook Watch, Reels, Videos, fb.watch
            host == "fb.watch" -> true
            host == "facebook.com" || host == "fb.com" -> {
                path.contains("/reel") ||
                        path.contains("/watch") ||
                        path.contains("/videos") ||
                        path.startsWith("/share/r/") ||
                        path.startsWith("/share/v/") ||
                        query.contains("v=")
            }

            // TikTok
            host == "tiktok.com" || host.endsWith(".tiktok.com") -> {
                host != "tiktok.com" || path.contains("/video/") || path.startsWith("/t/") || path.startsWith("/@")
            }

            // X / Twitter video/status posts
            host == "x.com" || host == "twitter.com" -> path.contains("/status/")

            // Reddit video links & posts
            host == "v.redd.it" -> true
            host == "reddit.com" || host == "redd.it" -> path.contains("/comments/") || host == "redd.it"

            // Vimeo, Dailymotion, Twitch, SoundCloud, Pinterest, Threads & regional short-video platforms
            host == "vimeo.com" || host == "player.vimeo.com" -> path.any { it.isDigit() }
            host == "dailymotion.com" || host == "dai.ly" -> host == "dai.ly" || path.contains("/video/")
            host == "twitch.tv" || host == "clips.twitch.tv" -> host == "clips.twitch.tv" || path.contains("/videos/") || path.contains("/clip/")
            host == "soundcloud.com" || host == "on.soundcloud.com" -> path.length > 1
            host == "pinterest.com" || host == "pin.it" -> host == "pin.it" || path.startsWith("/pin/")
            host == "threads.net" -> path.contains("/post/")
            host == "bilibili.com" || host == "b23.tv" -> true
            host == "rumble.com" || host == "odysee.com" -> path.length > 1
            host == "sharechat.com" || host == "mojapp.in" || host == "myjosh.in" || host == "likee.video" -> true

            else -> false
        }
    }
}

// ── Draggable Minimized Browser Resume Pill ─────────────────────────

@Composable
private fun MinimizedBrowserResumePill(
    url: String,
    pageTitle: String,
    containerSize: IntSize,
    onResume: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = rememberAppAccentPalette()
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current

    var pillSize by remember { mutableStateOf(IntSize.Zero) }
    var offsetX by remember { mutableFloatStateOf(Float.NaN) }
    var offsetY by remember { mutableFloatStateOf(Float.NaN) }

    val marginPx = with(density) { 14.dp.toPx() }
    val bottomSafePx = with(density) { 104.dp.toPx() }
    val topSafePx = with(density) { 64.dp.toPx() }

    LaunchedEffect(containerSize, pillSize) {
        if (containerSize.width > 0 && containerSize.height > 0 && pillSize.width > 0 && pillSize.height > 0) {
            val maxX = (containerSize.width - pillSize.width - marginPx).coerceAtLeast(marginPx)
            val maxY = (containerSize.height - pillSize.height - bottomSafePx).coerceAtLeast(topSafePx)
            if (offsetX.isNaN() || offsetY.isNaN()) {
                offsetX = maxX
                offsetY = maxY
            } else {
                offsetX = offsetX.coerceIn(marginPx, maxX)
                offsetY = offsetY.coerceIn(topSafePx, maxY)
            }
        }
    }

    val hostLabel = remember(url) {
        try {
            Uri.parse(url).host?.removePrefix("www.") ?: "Browser"
        } catch (_: Exception) {
            "Browser"
        }
    }
    val displayTitle = pageTitle.takeIf { it.isNotBlank() && it != url } ?: hostLabel

    val effectiveX = if (offsetX.isNaN()) 16 else offsetX.roundToInt()
    val effectiveY = if (offsetY.isNaN()) 220 else offsetY.roundToInt()

    Surface(
        modifier = modifier
            .offset { IntOffset(effectiveX, effectiveY) }
            .onSizeChanged { pillSize = it }
            .shadow(12.dp, RoundedCornerShape(24.dp), ambientColor = palette.accent, spotColor = palette.accent)
            .pointerInput(containerSize, pillSize) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val maxX = (containerSize.width - pillSize.width - marginPx).coerceAtLeast(marginPx)
                    val maxY = (containerSize.height - pillSize.height - bottomSafePx).coerceAtLeast(topSafePx)
                    val baseX = if (offsetX.isNaN()) maxX else offsetX
                    val baseY = if (offsetY.isNaN()) maxY else offsetY
                    offsetX = (baseX + dragAmount.x).coerceIn(marginPx, maxX)
                    offsetY = (baseY + dragAmount.y).coerceIn(topSafePx, maxY)
                }
            }
            .widthIn(min = 168.dp, max = 236.dp),
        shape = RoundedCornerShape(24.dp),
        color = palette.surface,
        border = BorderStroke(1.25.dp, palette.accent.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier
                .clickable {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onResume()
                }
                .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(palette.accent, palette.accentEnd))),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(16.dp)) {
                    val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                    val r = size.minDimension * 0.44f
                    val c = Offset(size.width / 2f, size.height / 2f)
                    drawCircle(color = Color.White, radius = r, center = c, style = stroke)
                    drawLine(
                        color = Color.White,
                        start = Offset(c.x - r, c.y),
                        end = Offset(c.x + r, c.y),
                        strokeWidth = 1.4.dp.toPx()
                    )
                    drawOval(
                        color = Color.White,
                        topLeft = Offset(c.x - r * 0.48f, c.y - r),
                        size = Size(r * 0.96f, r * 2f),
                        style = Stroke(width = 1.3.dp.toPx())
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayTitle,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Tap to resume · $hostLabel",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(palette.surfaceSubtle)
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClose()
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(11.dp)) {
                    val s = 1.7.dp.toPx()
                    drawLine(palette.textSecondary, Offset(2f, 2f), Offset(size.width - 2f, size.height - 2f), s, StrokeCap.Round)
                    drawLine(palette.textSecondary, Offset(size.width - 2f, 2f), Offset(2f, size.height - 2f), s, StrokeCap.Round)
                }
            }
        }
    }
}

// ── Professional Material 3 Adaptive Bottom Navigation Bar ──────────

@Immutable
private data class BottomNavPalette(
    val barSurface: Color,
    val topHairline: Color,
    val activeIndicatorBg: Color,
    val activeIndicatorBorder: Color,
    val activeAccentStart: Color,
    val activeAccentEnd: Color,
    val activeContent: Color,
    val inactiveContent: Color,
    val badgeBg: Color,
    val badgeText: Color
)

private val LightBottomNavPalette = BottomNavPalette(
    barSurface = Color(0xFFFFFFFF),
    topHairline = Color(0xFFE2E8F0),
    activeIndicatorBg = Color(0xFFEFF6FF),
    activeIndicatorBorder = Color(0xFFBFDBFE),
    activeAccentStart = Color(0xFF1D4ED8),
    activeAccentEnd = Color(0xFF4F46E5),
    activeContent = Color(0xFF1D4ED8),
    inactiveContent = Color(0xFF64748B),
    badgeBg = Color(0xFF1D4ED8),
    badgeText = Color(0xFFFFFFFF)
)

private val DarkBottomNavPalette = BottomNavPalette(
    barSurface = Color(0xFF131C31),
    topHairline = Color(0xFF23314D),
    activeIndicatorBg = Color(0xFF172554),
    activeIndicatorBorder = Color(0xFF1E40AF),
    activeAccentStart = Color(0xFF3B82F6),
    activeAccentEnd = Color(0xFF6366F1),
    activeContent = Color(0xFF60A5FA),
    inactiveContent = Color(0xFF94A3B8),
    badgeBg = Color(0xFF2563EB),
    badgeText = Color(0xFFFFFFFF)
)

@Composable
private fun rememberBottomNavPalette(): BottomNavPalette {
    val app = rememberAppAccentPalette()
    return remember(app) {
        BottomNavPalette(
            barSurface = app.surface,
            topHairline = app.border,
            activeIndicatorBg = app.accentContainer,
            activeIndicatorBorder = app.accentBorder,
            activeAccentStart = app.accent,
            activeAccentEnd = app.accentEnd,
            activeContent = app.accentText,
            inactiveContent = app.textMuted,
            badgeBg = app.accent,
            badgeText = app.onAccent
        )
    }
}

@Composable
fun AppBottomNavigationBar(
    selectedTab: Int,
    activeDownloadCount: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = rememberBottomNavPalette()
    val haptic = LocalHapticFeedback.current

    Surface(
        color = palette.barSurface,
        tonalElevation = 0.dp,
        shadowElevation = 6.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            HorizontalDivider(
                color = palette.topHairline,
                thickness = 1.dp
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(66.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                BottomNavTabItem(
                    label = "Home",
                    isSelected = selectedTab == 0,
                    badgeCount = 0,
                    palette = palette,
                    modifier = Modifier.weight(1f),
                    icon = { tint, filled ->
                        HomeTabGlyph(
                            color = tint,
                            filled = filled,
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    onClick = {
                        if (selectedTab != 0) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onTabSelected(0)
                    }
                )

                BottomNavTabItem(
                    label = "My Files",
                    isSelected = selectedTab == 1,
                    badgeCount = activeDownloadCount,
                    palette = palette,
                    modifier = Modifier.weight(1f),
                    icon = { tint, filled ->
                        FilesTabGlyph(
                            color = tint,
                            filled = filled,
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    onClick = {
                        if (selectedTab != 1) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onTabSelected(1)
                    }
                )

                BottomNavTabItem(
                    label = "Me",
                    isSelected = selectedTab == 2,
                    badgeCount = 0,
                    palette = palette,
                    modifier = Modifier.weight(1f),
                    icon = { tint, filled ->
                        ProfileTabGlyph(
                            color = tint,
                            filled = filled,
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    onClick = {
                        if (selectedTab != 2) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onTabSelected(2)
                    }
                )
            }
        }
    }
}

@Composable
private fun BottomNavTabItem(
    label: String,
    isSelected: Boolean,
    badgeCount: Int,
    palette: BottomNavPalette,
    modifier: Modifier = Modifier,
    icon: @Composable (tint: Color, filled: Boolean) -> Unit,
    onClick: () -> Unit
) {
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) palette.activeContent else palette.inactiveContent,
        animationSpec = tween(durationMillis = 180),
        label = "navContentColor"
    )
    val indicatorBg by animateColorAsState(
        targetValue = if (isSelected) palette.activeIndicatorBg else Color.Transparent,
        animationSpec = tween(durationMillis = 180),
        label = "navIndicatorBg"
    )
    val indicatorBorder by animateColorAsState(
        targetValue = if (isSelected) palette.activeIndicatorBorder else Color.Transparent,
        animationSpec = tween(durationMillis = 180),
        label = "navIndicatorBorder"
    )
    val topBarWidth by animateDpAsState(
        targetValue = if (isSelected) 22.dp else 0.dp,
        animationSpec = tween(durationMillis = 180),
        label = "navTopAccentWidth"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isSelected) 1.06f else 1.0f,
        animationSpec = tween(durationMillis = 180),
        label = "navIconScale"
    )
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .semantics {
                selected = isSelected
                contentDescription = if (badgeCount > 0) "$label, $badgeCount active" else label
            },
        contentAlignment = Alignment.Center
    ) {
        // Subtle Top Gradient Selection Bar
        if (topBarWidth > 0.dp) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .width(topBarWidth)
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(bottomStart = 2.dp, bottomEnd = 2.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(palette.activeAccentStart, palette.activeAccentEnd)
                        )
                    )
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Tonal Icon Capsule + Optional Live Active Download Badge
            Box(
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(56.dp)
                        .height(32.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(indicatorBg)
                        .border(1.dp, indicatorBorder, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier.graphicsLayer {
                            scaleX = iconScale
                            scaleY = iconScale
                        }
                    ) {
                        icon(contentColor, isSelected)
                    }
                }

                if (badgeCount > 0) {
                    val badgeLabel = if (badgeCount > 99) "99+" else "$badgeCount"
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = (-6).dp, y = (-3).dp)
                            .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                            .clip(CircleShape)
                            .background(palette.badgeBg)
                            .border(1.5.dp, palette.barSurface, CircleShape)
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = badgeLabel,
                            color = palette.badgeText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 11.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = label,
                color = contentColor,
                fontSize = 11.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                letterSpacing = 0.1.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ── Self-Contained Geometric Tab Icons (Filled Active + Stroked Inactive) ──

@Composable
private fun HomeTabGlyph(
    color: Color,
    filled: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.095f
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)

        val housePath = Path().apply {
            moveTo(size.width * 0.16f, size.height * 0.48f)
            lineTo(size.width * 0.50f, size.height * 0.16f)
            lineTo(size.width * 0.84f, size.height * 0.48f)
            lineTo(size.width * 0.84f, size.height * 0.84f)
            lineTo(size.width * 0.60f, size.height * 0.84f)
            lineTo(size.width * 0.60f, size.height * 0.59f)
            lineTo(size.width * 0.40f, size.height * 0.59f)
            lineTo(size.width * 0.40f, size.height * 0.84f)
            lineTo(size.width * 0.16f, size.height * 0.84f)
            close()
        }

        if (filled) {
            drawPath(path = housePath, color = color.copy(alpha = 0.22f), style = Fill)
        }
        drawPath(path = housePath, color = color, style = stroke)
    }
}

@Composable
private fun FilesTabGlyph(
    color: Color,
    filled: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.095f
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)

        val folderPath = Path().apply {
            moveTo(size.width * 0.14f, size.height * 0.26f)
            lineTo(size.width * 0.42f, size.height * 0.26f)
            lineTo(size.width * 0.50f, size.height * 0.36f)
            lineTo(size.width * 0.86f, size.height * 0.36f)
            lineTo(size.width * 0.86f, size.height * 0.80f)
            lineTo(size.width * 0.14f, size.height * 0.80f)
            close()
        }

        if (filled) {
            drawPath(path = folderPath, color = color.copy(alpha = 0.22f), style = Fill)
        }
        drawPath(path = folderPath, color = color, style = stroke)

        // Subtle inner folder line accent
        drawLine(
            color = color,
            start = Offset(size.width * 0.28f, size.height * 0.58f),
            end = Offset(size.width * 0.72f, size.height * 0.58f),
            strokeWidth = strokeWidth * 0.85f,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun ProfileTabGlyph(
    color: Color,
    filled: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.095f
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)

        val headCenter = Offset(size.width * 0.50f, size.height * 0.33f)
        val headRadius = size.minDimension * 0.17f

        val shouldersPath = Path().apply {
            moveTo(size.width * 0.20f, size.height * 0.82f)
            cubicTo(
                size.width * 0.20f, size.height * 0.62f,
                size.width * 0.34f, size.height * 0.58f,
                size.width * 0.50f, size.height * 0.58f
            )
            cubicTo(
                size.width * 0.66f, size.height * 0.58f,
                size.width * 0.80f, size.height * 0.62f,
                size.width * 0.80f, size.height * 0.82f
            )
            close()
        }

        if (filled) {
            drawCircle(color = color.copy(alpha = 0.22f), radius = headRadius, center = headCenter, style = Fill)
            drawPath(path = shouldersPath, color = color.copy(alpha = 0.22f), style = Fill)
        }
        drawCircle(color = color, radius = headRadius, center = headCenter, style = stroke)
        drawPath(path = shouldersPath, color = color, style = stroke)
    }
}

@Preview(showBackground = true)
@Composable
fun AppBottomNavigationBarPreview() {
    var previewTab by remember { mutableIntStateOf(0) }
    VideoDownloaderTheme {
        AppBottomNavigationBar(
            selectedTab = previewTab,
            activeDownloadCount = 3,
            onTabSelected = { previewTab = it }
        )
    }
}

@Composable
fun MainScreenContent(
    currentUrl: String,
    onUrlChange: (String) -> Unit,
    videoInfo: VideoInfo?,
    isLoading: Boolean,
    errorMessage: String?,
    onFetchFormats: (String) -> Unit,
    onFormatSelected: (MediaFormat) -> Unit,
    onPlaylistDownloadSelected: (List<PlaylistItem>, MediaFormat, Boolean) -> Unit,
    onReset: () -> Unit,
    onNavigateToFiles: () -> Unit = {},
    activeBadgeCount: Int = 0,
    onOpenBrowser: (String) -> Unit = {},
    onPlayVideo: (TrendingVideo) -> Unit = {},
    onOpenSearchOverlay: () -> Unit = {}
) {
    HomeScreenContent(
        currentUrl = currentUrl,
        onUrlChange = onUrlChange,
        videoInfo = videoInfo,
        isLoading = isLoading,
        errorMessage = errorMessage,
        onFetchFormats = onFetchFormats,
        onFormatSelected = onFormatSelected,
        onPlaylistDownloadSelected = onPlaylistDownloadSelected,
        onReset = onReset,
        onOpenBrowser = onOpenBrowser,
        onPlayVideo = onPlayVideo,
        onOpenSearchOverlay = onOpenSearchOverlay
    )
}

fun openDownloadFolder(context: Context) {
    val downloadDir = File(
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
        "VideoDownloader"
    ).apply { if (!exists()) mkdirs() }

    val intents = mutableListOf<Intent>()

    // Strategy 1: Samsung My Files direct subfolder intent
    try {
        intents.add(Intent("com.sec.android.app.myfiles.PATH_SETTINGS").apply {
            putExtra("mDirPath", downloadDir.absolutePath)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    } catch (_: Exception) {}

    // Strategy 2: Xiaomi / Redmi / Poco File Explorer direct subfolder intent
    try {
        intents.add(Intent(Intent.ACTION_VIEW).apply {
            setClassName("com.mi.android.globalFileexplorer", "com.mi.android.globalFileexplorer.activity.FileActivity")
            putExtra("current_path", downloadDir.absolutePath)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    } catch (_: Exception) {}

    // Strategy 3: System DocumentsUI with INITIAL_URI & DocumentUri pointing to Download/VideoDownloader
    try {
        val docUri = DocumentsContract.buildDocumentUri(
            "com.android.externalstorage.documents",
            "primary:Download/VideoDownloader"
        )
        val treeUri = DocumentsContract.buildTreeDocumentUri(
            "com.android.externalstorage.documents",
            "primary:Download/VideoDownloader"
        )
        intents.add(Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(docUri, "vnd.android.document/directory")
            putExtra("android.provider.extra.INITIAL_URI", treeUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    } catch (_: Exception) {}

    // Strategy 4: FileProvider Folder URI with vnd.android.document/directory
    try {
        val authority = "${context.packageName}.provider"
        val folderUri = FileProvider.getUriForFile(context, authority, downloadDir)
        intents.add(Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(folderUri, "vnd.android.document/directory")
            putExtra("org.openintents.extra.ABSOLUTE_PATH", downloadDir.absolutePath)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    } catch (_: Exception) {}

    // Strategy 5: DownloadManager ACTION_VIEW_DOWNLOADS
    intents.add(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    })

    // Strategy 6: Generic Files Picker
    intents.add(Intent(Intent.ACTION_GET_CONTENT).apply {
        type = "*/*"
        addCategory(Intent.CATEGORY_OPENABLE)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    })

    // Try starting each intent sequentially until one succeeds
    for (intent in intents) {
        try {
            context.startActivity(intent)
            return
        } catch (e: Exception) {
            Log.d("MainActivity", "Folder intent failed: ${intent.action}", e)
        }
    }

    Toast.makeText(context, "Location: Download/VideoDownloader", Toast.LENGTH_LONG).show()
}

fun shareAppLink(
    context: Context,
    downloadUrl: String = "https://github.com/arvindminz/video-downloader-releases/releases/download/Downloader/VideoDownloader.v1.2.0.apk",
    version: String = "1.2.0"
) {
    val shareMessage = """
        🎥 Video Downloader ($version) — Fast & Private Media Downloader!

        Download videos & audio in 4K, 1080p, 720p, MP3/M4A from YouTube, Instagram, TikTok, Facebook, Twitter, and 1000+ sites with multi-threaded speed!

        📥 Download latest APK:
        $downloadUrl
    """.trimIndent()

    try {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Video Downloader App")
            putExtra(Intent.EXTRA_TEXT, shareMessage)
        }
        context.startActivity(Intent.createChooser(intent, "Share Download Link via"))
    } catch (e: Exception) {
        Log.e("MainActivity", "Failed to share link", e)
    }
}
