package com.example.videodownloader

import android.os.Build
import android.util.Log
import android.widget.Toast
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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.ThumbUp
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Modern, WCAG AA accessible color palette for MeScreen.
 * Follows a 60-30-10 neutral slate + deep sapphire cobalt distribution
 * with verified >= 4.5:1 foreground-to-surface contrast in both Light and Dark themes.
 */
@Immutable
private data class MeScreenPalette(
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
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val starActive: Color,
    val starInactive: Color,
    val badgeAlert: Color
)

private val LightMePalette = MeScreenPalette(
    canvas = Color(0xFFF6F8FB),            // Cool mist neutral canvas
    surface = Color(0xFFFFFFFF),           // Crisp elevated card surface
    surfaceSubtle = Color(0xFFEEF2F7),     // Tonal icon tiles & segmented track
    border = Color(0xFFE2E8F0),            // 1dp hairline card border
    divider = Color(0xFFF1F5F9),           // Subtle inset list divider
    textPrimary = Color(0xFF0F172A),       // Slate 900 (17.8:1 on white)
    textSecondary = Color(0xFF475569),     // Slate 600 (7.5:1 on white)
    textMuted = Color(0xFF64748B),         // Slate 500 (4.76:1 on white)
    accent = Color(0xFF1D4ED8),            // Deep Sapphire Cobalt (6.7:1 with white)
    onAccent = Color(0xFFFFFFFF),
    accentContainer = Color(0xFFEFF6FF),   // Soft Cobalt tint
    onAccentContainer = Color(0xFF1E3A8A), // Deep Indigo-Blue (9.6:1 on container)
    accentBorder = Color(0xFFBFDBFE),
    success = Color(0xFF047857),           // Emerald 700 (5.4:1 on white)
    successContainer = Color(0xFFECFDF5),
    onSuccessContainer = Color(0xFF065F46),
    starActive = Color(0xFFD97706),        // Rich Amber 600
    starInactive = Color(0xFFCBD5E1),
    badgeAlert = Color(0xFFDC2626)         // Accessible Crimson 600
)

private val DarkMePalette = MeScreenPalette(
    canvas = Color(0xFF0B1120),            // Deep obsidian slate canvas
    surface = Color(0xFF131C31),           // Elevated slate card surface
    surfaceSubtle = Color(0xFF1C2842),     // Tonal icon tiles & segmented track
    border = Color(0xFF23314D),            // 1dp hairline border
    divider = Color(0xFF1E2B45),           // Subtle inset list divider
    textPrimary = Color(0xFFF8FAFC),       // Slate 50 (16.0:1 on surface)
    textSecondary = Color(0xFFCBD5E1),     // Slate 300 (11.2:1 on surface)
    textMuted = Color(0xFF94A3B8),         // Slate 400 (6.4:1 on surface)
    accent = Color(0xFF2563EB),            // Vibrant Cobalt (5.17:1 with white)
    onAccent = Color(0xFFFFFFFF),
    accentContainer = Color(0xFF172554),   // Deep Cobalt container
    onAccentContainer = Color(0xFFDBEAFE), // Pale Cobalt text (10.9:1 on container)
    accentBorder = Color(0xFF1E40AF),
    success = Color(0xFF34D399),           // Emerald 400 (9.7:1 on surface)
    successContainer = Color(0xFF064E3B),
    onSuccessContainer = Color(0xFFD1FAE5),
    starActive = Color(0xFFFBBF24),        // Luminous Amber 400
    starInactive = Color(0xFF475569),
    badgeAlert = Color(0xFFF87171)         // Luminous Red 400
)

@Composable
private fun rememberMePalette(themeMode: ThemeMode): MeScreenPalette {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val app = rememberAppAccentPalette(forceDark = isDark)
    return remember(app) {
        MeScreenPalette(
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
            success = app.success,
            successContainer = app.successContainer,
            onSuccessContainer = app.onSuccessContainer,
            starActive = if (app.isDark) Color(0xFFFBBF24) else Color(0xFFD97706),
            starInactive = if (app.isDark) Color(0xFF475569) else Color(0xFFCBD5E1),
            badgeAlert = app.danger
        )
    }
}

@Composable
fun MeScreen(
    onNavigateToFiles: () -> Unit,
    onOpenDialog: (String) -> Unit,
    onFetchFormats: (String) -> Unit,
    onOpenBrowser: (String) -> Unit,
    activeBadgeCount: Int = 0,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    onThemeModeChange: (ThemeMode) -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val palette = rememberMePalette(themeMode)
    val scrollState = rememberScrollState()

    // Installed Package Info
    val packageInfo = remember(context) {
        try {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        } catch (_: Exception) {
            null
        }
    }

    val installedVersionName = packageInfo?.versionName ?: "v1.0.0"
    val installedVersionCode = remember(packageInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo?.longVersionCode ?: 1L
        } else {
            @Suppress("DEPRECATION")
            packageInfo?.versionCode?.toLong() ?: 1L
        }
    }

    // In-App Update & Dialog State
    var showUpdateDialog by remember { mutableStateOf(false) }
    var showRatingDialog by remember { mutableStateOf(false) }
    var showFeedbackDialog by remember { mutableStateOf(false) }

    fun getDynamicApkUrl(version: String): String {
        val cleanVer = if (version.startsWith("v")) version else "v$version"
        return "https://github.com/arvindminz/video-downloader-releases/releases/download/Downloader/VideoDownloader.$cleanVer.apk"
    }

    var isCheckingUpdate by remember { mutableStateOf(false) }
    var hasUpdate by remember { mutableStateOf(false) }
    var updateVersion by remember { mutableStateOf(installedVersionName) }
    var updateDownloadUrl by remember(installedVersionName) {
        mutableStateOf(getDynamicApkUrl(installedVersionName))
    }
    var updateReleaseNotes by remember { mutableStateOf("Regular maintenance update.") }

    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var updateProgressPercent by remember { mutableIntStateOf(0) }

    fun triggerInAppUpdate() {
        Toast.makeText(context, "Downloading APK update to Downloads section...", Toast.LENGTH_SHORT).show()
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
            url = updateDownloadUrl,
            title = "VideoDownloader Update ($updateVersion)",
            format = apkFormat,
            durationSeconds = 0L
        )
        onNavigateToFiles()
    }

    suspend fun performUpdateCheck() {
        isCheckingUpdate = true
        withContext(Dispatchers.IO) {
            try {
                val url = URL("https://video-downloader-telemetry.arvindminz158.workers.dev/api/check-update?version_code=$installedVersionCode")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 4000
                    readTimeout = 4000
                }
                if (conn.responseCode == 200) {
                    val jsonStr = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(jsonStr)
                    val updateAvailable = json.optBoolean("has_update", false) || json.optBoolean("update_available", false)
                    val fetchedVer = if (json.has("latest_version")) json.optString("latest_version") else json.optString("version_name", installedVersionName)
                    val isNewer = updateAvailable && AppUpdateInstaller.isVersionHigher(fetchedVer, installedVersionName)
                    withContext(Dispatchers.Main) {
                        hasUpdate = isNewer
                        val fetchedUrl = json.optString("download_url", "")
                        updateVersion = fetchedVer
                        updateDownloadUrl = if (fetchedUrl.isNotBlank() && fetchedUrl.contains(".apk")) {
                            fetchedUrl
                        } else {
                            getDynamicApkUrl(fetchedVer)
                        }
                        updateReleaseNotes = json.optString("release_notes", "Regular maintenance update.")
                        isCheckingUpdate = false
                    }
                } else {
                    withContext(Dispatchers.Main) { isCheckingUpdate = false }
                }
            } catch (e: Exception) {
                Log.w("MeScreen", "Update check failed", e)
                withContext(Dispatchers.Main) { isCheckingUpdate = false }
            }
        }
    }

    fun submitRating(stars: Int) {
        RatingPromptHelper.markUserHasRated(context)
        coroutineScope.launch(Dispatchers.IO) {
            try {
                val installId = TelemetryHelper.getOrCreateInstallId(context)
                val deviceModel = "${Build.MANUFACTURER.uppercase()} ${Build.MODEL}"
                val json = JSONObject().apply {
                    put("install_id", installId)
                    put("stars", stars)
                    put("device_model", deviceModel)
                }

                val url = URL("https://video-downloader-telemetry.arvindminz158.workers.dev/api/rating")
                val conn = (url.openConnection() as HttpURLConnection).apply {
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
                Log.d("MeScreen", "Rating submitted response code: $code")

                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Thank you for rating us $stars stars!", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Log.w("MeScreen", "Rating submit failed", e)
            }
        }
    }

    fun submitFeedback(review: String) {
        coroutineScope.launch(Dispatchers.IO) {
            try {
                val installId = TelemetryHelper.getOrCreateInstallId(context)
                val deviceModel = "${Build.MANUFACTURER.uppercase()} ${Build.MODEL}"
                val json = JSONObject().apply {
                    put("install_id", installId)
                    put("review", review)
                    put("device_model", deviceModel)
                }

                val url = URL("https://video-downloader-telemetry.arvindminz158.workers.dev/api/feedback")
                val conn = (url.openConnection() as HttpURLConnection).apply {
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
                Log.d("MeScreen", "Feedback submitted response code: $code")

                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Thank you for your feedback!", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Log.w("MeScreen", "Feedback submit failed", e)
            }
        }
    }

    // Initial background check for Cloudflare Worker API updates
    LaunchedEffect(Unit) {
        performUpdateCheck()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // ── Top Profile & Brand Header ──
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.accentContainer)
                                .border(1.dp, palette.accentBorder, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.user),
                                contentDescription = "User Profile",
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Video Downloader",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Version $installedVersionName",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    TopRightDownloadButton(
                        badgeCount = activeBadgeCount,
                        onClick = onNavigateToFiles
                    )
                }

                HorizontalDivider(thickness = 1.dp, color = palette.divider)

                // Accessible 3-Option Segmented Theme Switcher (System / Light / Dark)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Appearance",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textSecondary
                    )
                    ThemeModeSegmentedControl(
                        themeMode = themeMode,
                        onThemeModeChange = onThemeModeChange,
                        palette = palette
                    )
                }
            }
        }

        // ── Prominent In-App Update Banner (Animated when update is available) ──
        AnimatedVisibility(
            visible = hasUpdate,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.accentContainer,
                border = BorderStroke(1.dp, palette.accentBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(enabled = !isDownloadingUpdate) { triggerInAppUpdate() }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.accent),
                            contentAlignment = Alignment.Center
                        ) {
                            UpdateArrowGlyph(
                                color = palette.onAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Update available · $updateVersion",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.onAccentContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isDownloadingUpdate) {
                                    "Downloading update... $updateProgressPercent%"
                                } else {
                                    updateReleaseNotes
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.onAccentContainer.copy(alpha = 0.85f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Button(
                        onClick = { triggerInAppUpdate() },
                        enabled = !isDownloadingUpdate,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent,
                            disabledContainerColor = palette.accent.copy(alpha = 0.5f),
                            disabledContentColor = palette.onAccent
                        )
                    ) {
                        Text(
                            text = if (isDownloadingUpdate) "$updateProgressPercent%" else "Update",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // ── Quick Actions Section (4 Primary Items: My Files, Share, Like us, Update) ──
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Quick actions",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = palette.textSecondary,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 18.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    MeMenuItem(
                        iconRes = R.drawable.folder,
                        label = "My Files",
                        palette = palette,
                        modifier = Modifier.weight(1f),
                        onClick = { openDownloadFolder(context) }
                    )
                    MeMenuItem(
                        iconRes = R.drawable.share,
                        label = "Share",
                        palette = palette,
                        modifier = Modifier.weight(1f),
                        onClick = { shareAppLink(context, updateDownloadUrl, updateVersion) }
                    )
                    MeMenuItem(
                        iconVector = Icons.Rounded.ThumbUp,
                        label = "Like us",
                        palette = palette,
                        modifier = Modifier.weight(1f),
                        onClick = { showRatingDialog = true }
                    )
                    MeMenuItem(
                        iconRes = R.drawable.refresh,
                        label = if (isDownloadingUpdate) "$updateProgressPercent%" else "Update",
                        hasBadge = hasUpdate,
                        palette = palette,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            showUpdateDialog = true
                            coroutineScope.launch {
                                performUpdateCheck()
                            }
                        }
                    )
                }
            }
        }

        // ── Preferences & Support Section (3 Items: Feedback, Settings, Privacy) ──
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Preferences & support",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = palette.textSecondary,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    MeSettingsRow(
                        iconRes = R.drawable.feedback,
                        title = "Feedback",
                        subtitle = "Suggest features or report an issue",
                        palette = palette,
                        onClick = { showFeedbackDialog = true }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 68.dp, end = 16.dp),
                        thickness = 1.dp,
                        color = palette.divider
                    )
                    MeSettingsRow(
                        iconRes = R.drawable.settings,
                        title = "Settings",
                        subtitle = "Downloads, storage and app preferences",
                        palette = palette,
                        onClick = { onOpenDialog("settings") }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 68.dp, end = 16.dp),
                        thickness = 1.dp,
                        color = palette.divider
                    )
                    MeSettingsRow(
                        iconRes = R.drawable.privacy,
                        title = "Privacy",
                        subtitle = "Permissions and data policy",
                        palette = palette,
                        onClick = { onOpenDialog("privacy") }
                    )
                }
            }
        }

        // ── Quiet Version Metadata Footer ──
        Text(
            text = "Video Downloader · $installedVersionName (Build $installedVersionCode)",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 12.dp)
        )
    }

    if (showUpdateDialog) {
        AppUpdateDialog(
            installedVersionName = installedVersionName,
            installedVersionCode = installedVersionCode,
            isChecking = isCheckingUpdate,
            hasUpdate = hasUpdate,
            updateVersion = updateVersion,
            updateReleaseNotes = updateReleaseNotes,
            onUpdateNow = { triggerInAppUpdate() },
            onDismiss = { showUpdateDialog = false },
            palette = palette
        )
    }

    if (showRatingDialog) {
        RatingDialog(
            onRatingSubmit = { stars -> submitRating(stars) },
            onDismiss = { showRatingDialog = false },
            palette = palette
        )
    }

    if (showFeedbackDialog) {
        FeedbackDialog(
            onFeedbackSubmit = { review -> submitFeedback(review) },
            onDismiss = { showFeedbackDialog = false },
            palette = palette
        )
    }
}

@Composable
private fun ThemeModeSegmentedControl(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    palette: MeScreenPalette
) {
    val options = remember {
        listOf(
            ThemeMode.SYSTEM to "System",
            ThemeMode.LIGHT to "Light",
            ThemeMode.DARK to "Dark"
        )
    }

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
            options.forEach { (mode, label) ->
                val isSelected = themeMode == mode
                val containerColor = if (isSelected) palette.surface else Color.Transparent
                val contentColor = if (isSelected) palette.accent else palette.textSecondary
                val borderStroke = if (isSelected) BorderStroke(1.dp, palette.border) else null

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = containerColor,
                    border = borderStroke,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .semantics {
                            selected = isSelected
                            contentDescription = "$label theme"
                        }
                        .clickable(role = Role.RadioButton) {
                            onThemeModeChange(mode)
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        ThemeModeGlyph(
                            mode = mode,
                            color = contentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) palette.textPrimary else palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MeSettingsRow(
    iconRes: Int,
    title: String,
    subtitle: String,
    palette: MeScreenPalette,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.surfaceSubtle),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Icon(
            imageVector = Icons.Rounded.KeyboardArrowRight,
            contentDescription = "Open $title",
            tint = palette.textMuted,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
fun RatingDialog(
    onRatingSubmit: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = rememberMePalette(ThemeMode.SYSTEM)
    RatingDialog(
        onRatingSubmit = onRatingSubmit,
        onDismiss = onDismiss,
        palette = palette
    )
}

@Composable
private fun RatingDialog(
    onRatingSubmit: (Int) -> Unit,
    onDismiss: () -> Unit,
    palette: MeScreenPalette
) {
    var selectedStars by remember { mutableIntStateOf(5) }
    val ratingLabel = when (selectedStars) {
        5 -> "Excellent"
        4 -> "Very good"
        3 -> "Good"
        2 -> "Fair"
        else -> "Needs improvement"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.accentContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ThumbUp,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Rate Video Downloader",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            }
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                Text(
                    text = "Select a rating to share your experience.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    (1..5).forEach { star ->
                        val isFilled = star <= selectedStars
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .semantics {
                                    contentDescription = "Rate $star out of 5 stars"
                                    selected = star == selectedStars
                                }
                                .clickable(role = Role.RadioButton) {
                                    selectedStars = star
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = if (isFilled) palette.starActive else palette.starInactive,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "$selectedStars / 5 · $ratingLabel",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.accent
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onRatingSubmit(selectedStars)
                    onDismiss()
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                )
            ) {
                Text("Submit rating", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.border),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textSecondary)
            ) {
                Text("Cancel", fontWeight = FontWeight.Medium)
            }
        }
    )
}

@Composable
fun FeedbackDialog(
    onFeedbackSubmit: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = rememberMePalette(ThemeMode.SYSTEM)
    FeedbackDialog(
        onFeedbackSubmit = onFeedbackSubmit,
        onDismiss = onDismiss,
        palette = palette
    )
}

@Composable
private fun FeedbackDialog(
    onFeedbackSubmit: (String) -> Unit,
    onDismiss: () -> Unit,
    palette: MeScreenPalette
) {
    var reviewText by remember { mutableStateOf("") }
    val maxCharacters = 500

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "Send feedback",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Share feature requests, issues, or improvements you would like to see.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                OutlinedTextField(
                    value = reviewText,
                    onValueChange = { next ->
                        if (next.length <= maxCharacters) {
                            reviewText = next
                        }
                    },
                    placeholder = {
                        Text(
                            text = "Write your feedback here...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textMuted
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.border,
                        focusedContainerColor = palette.canvas,
                        unfocusedContainerColor = palette.canvas,
                        cursorColor = palette.accent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp),
                    maxLines = 5
                )
                Text(
                    text = "${reviewText.length} / $maxCharacters",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (reviewText.isNotBlank()) {
                        onFeedbackSubmit(reviewText.trim())
                    }
                    onDismiss()
                },
                enabled = reviewText.isNotBlank(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent,
                    disabledContainerColor = palette.surfaceSubtle,
                    disabledContentColor = palette.textMuted
                )
            ) {
                Text("Submit", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.border),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textSecondary)
            ) {
                Text("Cancel", fontWeight = FontWeight.Medium)
            }
        }
    )
}

@Composable
fun AppUpdateDialog(
    installedVersionName: String,
    installedVersionCode: Long,
    isChecking: Boolean,
    hasUpdate: Boolean,
    updateVersion: String,
    updateReleaseNotes: String,
    onUpdateNow: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = rememberMePalette(ThemeMode.SYSTEM)
    AppUpdateDialog(
        installedVersionName = installedVersionName,
        installedVersionCode = installedVersionCode,
        isChecking = isChecking,
        hasUpdate = hasUpdate,
        updateVersion = updateVersion,
        updateReleaseNotes = updateReleaseNotes,
        onUpdateNow = onUpdateNow,
        onDismiss = onDismiss,
        palette = palette
    )
}

@Composable
private fun AppUpdateDialog(
    installedVersionName: String,
    installedVersionCode: Long,
    isChecking: Boolean,
    hasUpdate: Boolean,
    updateVersion: String,
    updateReleaseNotes: String,
    onUpdateNow: () -> Unit,
    onDismiss: () -> Unit,
    palette: MeScreenPalette
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.accentContainer),
                    contentAlignment = Alignment.Center
                ) {
                    UpdateArrowGlyph(
                        color = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "App updates",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.surfaceSubtle,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Installed build",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Version",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                            Text(
                                text = installedVersionName,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Version code",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                            Text(
                                text = "$installedVersionCode",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                        }
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = palette.divider)

                if (isChecking) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = palette.accent
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Checking for updates...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                } else if (hasUpdate) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.accentContainer,
                        border = BorderStroke(1.dp, palette.accentBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "New version ready: $updateVersion",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.onAccentContainer
                            )
                            Text(
                                text = updateReleaseNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.onAccentContainer.copy(alpha = 0.88f)
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.successContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Up to date",
                                tint = palette.success,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Your app is up to date.",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.onSuccessContainer
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (hasUpdate && !isChecking) {
                Button(
                    onClick = {
                        onDismiss()
                        onUpdateNow()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    )
                ) {
                    Text("Update now", fontWeight = FontWeight.SemiBold)
                }
            } else {
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    )
                ) {
                    Text("Done", fontWeight = FontWeight.SemiBold)
                }
            }
        },
        dismissButton = {
            if (hasUpdate && !isChecking) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.border),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textSecondary)
                ) {
                    Text("Later", fontWeight = FontWeight.Medium)
                }
            }
        }
    )
}

@Composable
fun MeMenuItem(
    iconText: String? = null,
    iconRes: Int? = null,
    label: String,
    hasBadge: Boolean = false,
    onClick: () -> Unit
) {
    val palette = rememberMePalette(ThemeMode.SYSTEM)
    MeMenuItem(
        iconText = iconText,
        iconRes = iconRes,
        iconVector = null,
        label = label,
        hasBadge = hasBadge,
        palette = palette,
        modifier = Modifier.width(76.dp),
        onClick = onClick
    )
}

@Composable
private fun MeMenuItem(
    iconText: String? = null,
    iconRes: Int? = null,
    iconVector: ImageVector? = null,
    label: String,
    hasBadge: Boolean = false,
    palette: MeScreenPalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp)
    ) {
        Box(
            modifier = Modifier.size(50.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surfaceSubtle),
                contentAlignment = Alignment.Center
            ) {
                when {
                    iconRes != null -> {
                        Image(
                            painter = painterResource(id = iconRes),
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    iconVector != null -> {
                        Icon(
                            imageVector = iconVector,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    iconText != null -> {
                        Text(
                            text = iconText,
                            fontSize = 18.sp,
                            color = palette.textPrimary
                        )
                    }
                }
            }

            if (hasBadge) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .align(Alignment.TopEnd)
                        .clip(CircleShape)
                        .background(palette.surface)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(palette.badgeAlert)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Self-contained geometric vector glyphs so MeScreen does not require
 * material-icons-extended as an extra Gradle dependency.
 */
@Composable
private fun ThemeModeGlyph(
    mode: ThemeMode,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.11f
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val center = Offset(size.width / 2f, size.height / 2f)

        when (mode) {
            ThemeMode.LIGHT -> {
                val coreRadius = size.minDimension * 0.22f
                drawCircle(color = color, radius = coreRadius, center = center, style = stroke)
                val inner = size.minDimension * 0.34f
                val outer = size.minDimension * 0.45f
                for (i in 0 until 8) {
                    val angle = i * (PI / 4.0)
                    val start = Offset(
                        center.x + (inner * cos(angle)).toFloat(),
                        center.y + (inner * sin(angle)).toFloat()
                    )
                    val end = Offset(
                        center.x + (outer * cos(angle)).toFloat(),
                        center.y + (outer * sin(angle)).toFloat()
                    )
                    drawLine(color = color, start = start, end = end, strokeWidth = strokeWidth, cap = StrokeCap.Round)
                }
            }

            ThemeMode.DARK -> {
                val path = Path().apply {
                    moveTo(size.width * 0.62f, size.height * 0.16f)
                    cubicTo(
                        size.width * 0.36f, size.height * 0.22f,
                        size.width * 0.28f, size.height * 0.60f,
                        size.width * 0.56f, size.height * 0.78f
                    )
                    cubicTo(
                        size.width * 0.70f, size.height * 0.84f,
                        size.width * 0.84f, size.height * 0.78f,
                        size.width * 0.88f, size.height * 0.66f
                    )
                    cubicTo(
                        size.width * 0.66f, size.height * 0.72f,
                        size.width * 0.48f, size.height * 0.50f,
                        size.width * 0.62f, size.height * 0.16f
                    )
                    close()
                }
                drawPath(path = path, color = color, style = stroke)
            }

            ThemeMode.SYSTEM -> {
                // Clean contrast half-circle / device-sync mark
                val radius = size.minDimension * 0.38f
                drawCircle(color = color, radius = radius, center = center, style = stroke)
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2f, radius * 2f)
                )
            }
        }
    }
}

@Composable
private fun UpdateArrowGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.11f
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val cx = size.width / 2f

        // Vertical shaft
        drawLine(
            color = color,
            start = Offset(cx, size.height * 0.18f),
            end = Offset(cx, size.height * 0.64f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
        // Downward arrow head
        val head = Path().apply {
            moveTo(size.width * 0.30f, size.height * 0.46f)
            lineTo(cx, size.height * 0.66f)
            lineTo(size.width * 0.70f, size.height * 0.46f)
        }
        drawPath(path = head, color = color, style = stroke)
        // Tray base
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.18f, size.height * 0.76f),
            size = Size(size.width * 0.64f, size.height * 0.10f),
            cornerRadius = CornerRadius(strokeWidth, strokeWidth)
        )
    }
}

@Preview(name = "MeScreen - Light", showBackground = true)
@Composable
fun MeScreenPreview() {
    com.example.videodownloader.ui.theme.VideoDownloaderTheme {
        MeScreen(
            onNavigateToFiles = {},
            onOpenDialog = {},
            onFetchFormats = {},
            onOpenBrowser = {},
            activeBadgeCount = 2,
            themeMode = ThemeMode.LIGHT
        )
    }
}

@Preview(name = "MeScreen - Dark", showBackground = true)
@Composable
fun MeScreenDarkPreview() {
    com.example.videodownloader.ui.theme.VideoDownloaderTheme {
        MeScreen(
            onNavigateToFiles = {},
            onOpenDialog = {},
            onFetchFormats = {},
            onOpenBrowser = {},
            activeBadgeCount = 2,
            themeMode = ThemeMode.DARK
        )
    }
}
