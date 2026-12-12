package com.example.videodownloader

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.File
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Cohesive WCAG AA Light & Dark palette harmonized with MeScreen, HomeScreen,
 * MyFilesScreen, and VideoPlayerScreen (Cool Slate + Deep Sapphire Cobalt).
 */
@Immutable
private data class DetailScreenPalette(
    val canvas: Color,
    val surface: Color,
    val surfaceSubtle: Color,
    val border: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentEnd: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val accentBorder: Color,
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val danger: Color
)

private val LightDetailPalette = DetailScreenPalette(
    canvas = Color(0xFFF6F8FB),
    surface = Color(0xFFFFFFFF),
    surfaceSubtle = Color(0xFFEEF2F7),
    border = Color(0xFFE2E8F0),
    divider = Color(0xFFF1F5F9),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF64748B),
    accent = Color(0xFF1D4ED8),
    accentEnd = Color(0xFF4F46E5),
    onAccent = Color(0xFFFFFFFF),
    accentContainer = Color(0xFFEFF6FF),
    onAccentContainer = Color(0xFF1E3A8A),
    accentBorder = Color(0xFFBFDBFE),
    success = Color(0xFF047857),
    successContainer = Color(0xFFECFDF5),
    onSuccessContainer = Color(0xFF065F46),
    danger = Color(0xFFDC2626)
)

private val DarkDetailPalette = DetailScreenPalette(
    canvas = Color(0xFF0B1120),
    surface = Color(0xFF131C31),
    surfaceSubtle = Color(0xFF1C2842),
    border = Color(0xFF23314D),
    divider = Color(0xFF1E2B45),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFCBD5E1),
    textMuted = Color(0xFF94A3B8),
    accent = Color(0xFF2563EB),
    accentEnd = Color(0xFF6366F1),
    onAccent = Color(0xFFFFFFFF),
    accentContainer = Color(0xFF172554),
    onAccentContainer = Color(0xFFDBEAFE),
    accentBorder = Color(0xFF1E40AF),
    success = Color(0xFF34D399),
    successContainer = Color(0xFF064E3B),
    onSuccessContainer = Color(0xFFD1FAE5),
    danger = Color(0xFFF87171)
)

@Composable
private fun rememberDetailPalette(): DetailScreenPalette {
    val app = rememberAppAccentPalette()
    return remember(app) {
        DetailScreenPalette(
            canvas = app.canvas,
            surface = app.surface,
            surfaceSubtle = app.surfaceSubtle,
            border = app.border,
            divider = app.divider,
            textPrimary = app.textPrimary,
            textSecondary = app.textSecondary,
            textMuted = app.textMuted,
            accent = app.accent,
            accentEnd = app.accentEnd,
            onAccent = app.onAccent,
            accentContainer = app.accentContainer,
            onAccentContainer = app.onAccentContainer,
            accentBorder = app.accentBorder,
            success = app.success,
            successContainer = app.successContainer,
            onSuccessContainer = app.onSuccessContainer,
            danger = app.danger
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LongFetchPresetDialog(
    url: String,
    onFormatSelected: (MediaFormat) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = rememberDetailPalette()
    val presetInfo = remember(url) { PresetFormats.getPresetVideoInfo(url) }
    var selectedTab by remember { mutableIntStateOf(0) }

    val displayHost = remember(url) {
        url.removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .substringBefore("/")
            .ifBlank { "Media link" }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.border),
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header Row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.accentContainer)
                            .border(1.dp, palette.accentBorder, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        ClockTimerGlyph(
                            color = palette.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Taking longer than usual",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$displayHost · Choose a quick preset or keep waiting",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Segmented Video / Audio Switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.surfaceSubtle)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val tabs = listOf(
                        "Video (${presetInfo.videoFormats.size})",
                        "Audio (${presetInfo.audioFormats.size})"
                    )
                    tabs.forEachIndexed { index, label ->
                        val isSelected = selectedTab == index
                        val tabBg by animateColorAsState(
                            targetValue = if (isSelected) palette.surface else Color.Transparent,
                            label = "presetTabBg"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(tabBg)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(1.dp, palette.border, RoundedCornerShape(9.dp))
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable(role = Role.Tab) { selectedTab = index }
                                .semantics { selected = isSelected },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) palette.accent else palette.textSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }

                val formats = if (selectedTab == 0) presetInfo.videoFormats else presetInfo.audioFormats

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 276.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(formats) { format ->
                        FormatRow(
                            format = format,
                            onSelect = { selectedFormat ->
                                onFormatSelected(selectedFormat)
                            }
                        )
                    }
                }

                HorizontalDivider(color = palette.divider, thickness = 1.dp)

                // Footer Action Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.heightIn(min = 42.dp)
                    ) {
                        Text(
                            text = "Keep Waiting",
                            fontWeight = FontWeight.SemiBold,
                            color = palette.accent
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullDetailPage(
    type: String,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val palette = rememberDetailPalette()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isPreview = LocalInspectionMode.current

    val (titleText, subtitleText) = when (type) {
        "app" -> "About the App" to "Capabilities & download engine"
        "developer" -> "About the Developer" to "Team, mission & architecture"
        "privacy" -> "Privacy Policy" to "Local-first data commitments"
        "version" -> "App Version" to "Build details & diagnostics"
        "settings" -> "App Settings" to "Downloads, storage & playback"
        else -> "Details" to "Application information"
    }

    var resetSignal by remember { mutableIntStateOf(0) }
    var showResetDialog by remember { mutableStateOf(false) }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = palette.surface,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    text = "Reset all settings?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            },
            text = {
                Text(
                    text = "This restores recommended defaults: Sapphire theme, System appearance, 4 download chunks, Internal Storage, In-App ExoPlayer enabled, and automatic update downloads enabled.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (!isPreview) {
                            SettingsRepository.setChunkCount(context, 4)
                            SettingsRepository.setDownloadLocation(context, "internal")
                            SettingsRepository.setUseInbuiltPlayer(context, true)
                            SettingsRepository.setAutoDownloadUpdates(context, true)
                            SettingsRepository.setAccentTheme(context, AppAccentTheme.COBALT)
                            SettingsRepository.setThemeMode(context, ThemeMode.SYSTEM)
                        }
                        resetSignal += 1
                        showResetDialog = false
                        Toast.makeText(context, "Settings reset to defaults", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
                ) {
                    Text("Reset", fontWeight = FontWeight.SemiBold, color = palette.onAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }

    Scaffold(
        containerColor = palette.canvas,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Tactile 44dp Back Button with subtle tonal container & custom vector chevron-arrow
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(palette.surfaceSubtle)
                            .border(1.dp, palette.border, RoundedCornerShape(13.dp))
                            .clickable(role = Role.Button) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onBack()
                            }
                            .semantics { contentDescription = "Navigate back" },
                        contentAlignment = Alignment.Center
                    ) {
                        BackArrowGlyph(
                            color = palette.textPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // Clean 2-Line Page Heading
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Contextual Header Action
                    when (type) {
                        "settings" -> {
                            TextButton(
                                onClick = { showResetDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.heightIn(min = 40.dp)
                            ) {
                                Text(
                                    text = "Reset",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.accent
                                )
                            }
                        }
                        "version" -> {
                            TextButton(
                                onClick = {
                                    copyDiagnosticsToClipboard(context, isPreview)
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.heightIn(min = 40.dp)
                            ) {
                                Text(
                                    text = "Copy info",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.accent
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = palette.border, thickness = 1.dp)
            }
        },
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            when (type) {
                "app" -> AboutAppContent(palette = palette)
                "developer" -> AboutDeveloperContent(palette = palette)
                "privacy" -> PrivacyPolicyContent(palette = palette)
                "version" -> AppVersionContent(palette = palette)
                "settings" -> key(resetSignal) {
                    SettingsPageContent()
                }
                else -> AboutAppContent(palette = palette)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsPageContent() {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val palette = rememberDetailPalette()
    val isPreview = LocalInspectionMode.current

    var selectedChunkCount by remember {
        mutableIntStateOf(if (isPreview) 4 else SettingsRepository.getChunkCount(context))
    }
    var selectedLocation by remember {
        mutableStateOf(if (isPreview) "internal" else SettingsRepository.getDownloadLocation(context))
    }
    var useInbuiltPlayer by remember {
        mutableStateOf(if (isPreview) true else SettingsRepository.getUseInbuiltPlayer(context))
    }
    var autoDownloadUpdates by remember {
        mutableStateOf(if (isPreview) true else SettingsRepository.getAutoDownloadUpdates(context))
    }
    var cacheBytes by remember {
        mutableLongStateOf(if (isPreview) 14_800_000L else calculateDirectorySize(context.cacheDir))
    }

    val storageStats = remember(isPreview) {
        if (isPreview) {
            DeviceStorageStats(usedBytes = 74_200_000_000L, totalBytes = 128_000_000_000L)
        } else {
            readInternalStorageStats()
        }
    }

    val activeAccentTheme by SettingsRepository.accentThemeFlow.collectAsState()
    val activeThemeMode by SettingsRepository.themeModeFlow.collectAsState()

    val chunkTiers = listOf(
        Triple(1, "1x", "Single stream · Lowest battery & data load"),
        Triple(2, "2x", "Dual stream · Gentle acceleration"),
        Triple(4, "4x", "Recommended · Balanced speed & stability"),
        Triple(8, "8x", "High speed · Ideal for fast Wi-Fi & 5G"),
        Triple(16, "16x", "Maximum acceleration · Best for large 4K files")
    )

    val activeChunkMeta = chunkTiers.find { it.first == selectedChunkCount }
        ?: Triple(selectedChunkCount, "${selectedChunkCount}x", "$selectedChunkCount concurrent streams")

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // ── Live Configuration Summary Card ──
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = palette.accentContainer,
            border = BorderStroke(1.dp, palette.accentBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(listOf(palette.accent, palette.accentEnd))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    SettingsGearGlyph(
                        color = palette.onAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Active profile · ${activeAccentTheme.displayName}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.onAccentContainer
                    )
                    val locationLabel = if (selectedLocation == "sdcard") "SD Card" else "Internal"
                    val playerLabel = if (useInbuiltPlayer) "In-App Player" else "External Player"
                    Text(
                        text = "$selectedChunkCount chunks · $locationLabel · $playerLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.onAccentContainer.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // ── Section 0: Appearance & Dynamic Color Theme ──
        DetailSectionBlock(
            title = "Appearance & color theme",
            subtitle = "Pick a color to re-skin buttons, tabs, progress bars, and accents app-wide",
            palette = palette
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // System / Light / Dark Mode Switcher
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.surfaceSubtle)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            ThemeMode.SYSTEM to "System",
                            ThemeMode.LIGHT to "Light",
                            ThemeMode.DARK to "Dark"
                        ).forEach { (mode, label) ->
                            val isSelected = activeThemeMode == mode
                            val bgColor by animateColorAsState(
                                targetValue = if (isSelected) palette.accent else Color.Transparent,
                                label = "themeModeBg"
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(bgColor)
                                    .clickable(role = Role.RadioButton) {
                                        if (!isPreview) {
                                            SettingsRepository.setThemeMode(context, mode)
                                        }
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    .semantics { selected = isSelected },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) palette.onAccent else palette.textSecondary
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = palette.divider, thickness = 1.dp)

                    // 8-Color Accent Swatch Grid (4 x 2)
                    val allThemes = remember { AppAccentTheme.values().toList() }
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        allThemes.chunked(4).forEach { rowThemes ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowThemes.forEach { themeOption ->
                                    val isSelected = activeAccentTheme == themeOption
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(
                                                if (isSelected) palette.accentContainer else Color.Transparent
                                            )
                                            .border(
                                                width = if (isSelected) 1.dp else 0.dp,
                                                color = if (isSelected) palette.accentBorder else Color.Transparent,
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            .clickable(role = Role.RadioButton) {
                                                if (!isPreview) {
                                                    SettingsRepository.setAccentTheme(context, themeOption)
                                                }
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            .padding(vertical = 10.dp, horizontal = 4.dp)
                                            .semantics {
                                                selected = isSelected
                                                contentDescription = "${themeOption.displayName} color theme"
                                            }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(themeOption.lightAccent, themeOption.lightAccentEnd)
                                                    )
                                                )
                                                .then(
                                                    if (isSelected) {
                                                        Modifier.border(2.dp, palette.surface, CircleShape)
                                                    } else Modifier
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isSelected) {
                                                Canvas(modifier = Modifier.size(14.dp)) {
                                                    val path = Path().apply {
                                                        moveTo(size.width * 0.16f, size.height * 0.52f)
                                                        lineTo(size.width * 0.42f, size.height * 0.78f)
                                                        lineTo(size.width * 0.86f, size.height * 0.24f)
                                                    }
                                                    drawPath(
                                                        path = path,
                                                        color = Color.White,
                                                        style = Stroke(
                                                            width = 2.2.dp.toPx(),
                                                            cap = StrokeCap.Round,
                                                            join = StrokeJoin.Round
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = themeOption.displayName,
                                            fontSize = 11.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) palette.onAccentContainer else palette.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // ── Section 1: Download Acceleration (Parallel Chunks) ──
        DetailSectionBlock(
            title = "Download acceleration",
            subtitle = "Concurrent stream chunks downloaded simultaneously",
            palette = palette
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            IconBadgeTile(palette = palette) {
                                SpeedBoltGlyph(
                                    color = palette.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Parallel download chunks",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = activeChunkMeta.third,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                            }
                        }
                    }

                    // Tactile Segmented Chunk Selector (1, 2, 4, 8, 16)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.surfaceSubtle)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        chunkTiers.forEach { (count, shortLabel, _) ->
                            val isSelected = selectedChunkCount == count
                            val bgColor by animateColorAsState(
                                targetValue = if (isSelected) palette.accent else Color.Transparent,
                                label = "chunkBg"
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(bgColor)
                                    .clickable(role = Role.RadioButton) {
                                        selectedChunkCount = count
                                        if (!isPreview) {
                                            SettingsRepository.setChunkCount(context, count)
                                        }
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    .semantics {
                                        selected = isSelected
                                        contentDescription = "$count parallel chunks"
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = shortLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) palette.onAccent else palette.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // ── Section 2: Storage Location & Device Free Space ──
        DetailSectionBlock(
            title = "Download storage",
            subtitle = "Choose where completed video and audio files are saved",
            palette = palette
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    StorageOptionRow(
                        title = "Internal Storage",
                        subtitle = "Downloads/VideoDownloader folder",
                        isSelected = selectedLocation == "internal",
                        palette = palette,
                        icon = {
                            FolderStorageGlyph(
                                color = if (selectedLocation == "internal") palette.accent else palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            selectedLocation = "internal"
                            if (!isPreview) {
                                SettingsRepository.setDownloadLocation(context, "internal")
                            }
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    )

                    HorizontalDivider(
                        color = palette.divider,
                        thickness = 1.dp,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    StorageOptionRow(
                        title = "SD Card / External Storage",
                        subtitle = "Saves to SD card when available, falls back to Internal",
                        isSelected = selectedLocation == "sdcard",
                        palette = palette,
                        icon = {
                            SdCardGlyph(
                                color = if (selectedLocation == "sdcard") palette.accent else palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            selectedLocation = "sdcard"
                            if (!isPreview) {
                                SettingsRepository.setDownloadLocation(context, "sdcard")
                            }
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    )

                    // Live Device Storage Bar
                    if (storageStats.totalBytes > 0L) {
                        HorizontalDivider(color = palette.divider, thickness = 1.dp)
                        val freeBytes = (storageStats.totalBytes - storageStats.usedBytes).coerceAtLeast(0L)
                        val usedFraction = (storageStats.usedBytes.toFloat() / storageStats.totalBytes.toFloat())
                            .coerceIn(0f, 1f)

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Device storage",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "${formatBytesReadable(freeBytes)} free of ${formatBytesReadable(storageStats.totalBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(palette.surfaceSubtle)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(usedFraction)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(palette.accent, palette.accentEnd)
                                            )
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }

        // ── Section 3: Playback & Updates ──
        DetailSectionBlock(
            title = "Playback & updates",
            subtitle = "Player integration and automatic release delivery",
            palette = palette
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsSwitchRow(
                        title = if (useInbuiltPlayer) "In-App ExoPlayer" else "External System Player",
                        subtitle = if (useInbuiltPlayer) {
                            "Plays videos directly inside the app with gestures & audio mode"
                        } else {
                            "Opens system app chooser such as VLC, MX Player, or Photos"
                        },
                        checked = useInbuiltPlayer,
                        palette = palette,
                        icon = {
                            PlayPlayerGlyph(
                                color = palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onCheckedChange = { checked ->
                            useInbuiltPlayer = checked
                            if (!isPreview) {
                                SettingsRepository.setUseInbuiltPlayer(context, checked)
                            }
                        }
                    )

                    HorizontalDivider(
                        color = palette.divider,
                        thickness = 1.dp,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    SettingsSwitchRow(
                        title = "Auto-Download Updates",
                        subtitle = if (autoDownloadUpdates) {
                            "Automatically fetches new releases in the background"
                        } else {
                            "Only download app updates when you tap Check for Updates"
                        },
                        checked = autoDownloadUpdates,
                        palette = palette,
                        icon = {
                            CloudUpdateGlyph(
                                color = palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onCheckedChange = { checked ->
                            autoDownloadUpdates = checked
                            if (!isPreview) {
                                SettingsRepository.setAutoDownloadUpdates(context, checked)
                            }
                        }
                    )
                }
            }
        }

        // ── Section 4: Maintenance ──
        DetailSectionBlock(
            title = "Maintenance",
            subtitle = "Manage temporary thumbnails and extraction cache",
            palette = palette
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) {
                            val cleared = if (isPreview) {
                                cacheBytes
                            } else {
                                clearCacheDirectory(context.cacheDir)
                            }
                            cacheBytes = if (isPreview) 0L else calculateDirectorySize(context.cacheDir)
                            Toast.makeText(
                                context,
                                if (cleared > 0L) "Cleared ${formatBytesReadable(cleared)} of cache" else "Cache is already clean",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IconBadgeTile(palette = palette) {
                        ResetGlyph(
                            color = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Clear temporary cache",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Currently using ${formatBytesReadable(cacheBytes)} · Safe to clear anytime",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }

                    Text(
                        text = if (cacheBytes > 0L) "Clear" else "Clean",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (cacheBytes > 0L) palette.accent else palette.success
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun AboutAppContent(palette: DetailScreenPalette) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Summary Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.linearGradient(listOf(palette.accent, palette.accentEnd))),
                        contentAlignment = Alignment.Center
                    ) {
                        InfoCircleGlyph(
                            color = palette.onAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Video Downloader",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Native Android media utility · 1,000+ supported sites",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }

                Text(
                    text = "Video Downloader is a high-performance native Android application designed to download videos and audio effortlessly from YouTube and over 1,000 supported websites directly to your device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    lineHeight = 20.sp
                )
            }
        }

        DetailSectionBlock(
            title = "Core capabilities",
            subtitle = "Built for speed, reliability, and high-resolution media",
            palette = palette
        ) {
            val features = listOf(
                "Parallel Chunk Streams" to "Multi-threaded fragment acceleration (up to 16 concurrent connections) for maximum throughput.",
                "Full Quality Range" to "Supports 4K (2160p), 1440p (2K), 1080p, 720p, 480p, 360p, 240p, and 144p resolutions.",
                "Audio Extraction" to "Extracts and converts audio streams directly into high-clarity MP3 or M4A format.",
                "Batch & Playlist Support" to "Select individual tracks or queue entire playlists and mixes seamlessly.",
                "Background Downloads" to "Expedited WorkManager jobs with WakeLocks finish downloads even when the screen is locked.",
                "Gallery Integration" to "Saves directly into your public Downloads directory for instant playback in any media app."
            )

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    features.forEachIndexed { index, (heading, body) ->
                        FeatureInfoRow(
                            title = heading,
                            description = body,
                            palette = palette
                        )
                        if (index < features.lastIndex) {
                            HorizontalDivider(
                                color = palette.divider,
                                thickness = 1.dp,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutDeveloperContent(palette: DetailScreenPalette) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Developer Profile Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(palette.accent, palette.accentEnd))),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "AM",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.onAccent
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Arvind Minz",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "VideoDownloader Team · Native Android Engineering",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }

                Text(
                    text = "Our goal is to build clean, responsive, and privacy-respecting Android utility applications focused on native performance, modern Jetpack Compose architecture, and a minimal memory footprint.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    lineHeight = 20.sp
                )
            }
        }

        // Architecture & Tech Stack Table
        DetailSectionBlock(
            title = "Technology stack",
            subtitle = "Core frameworks and native toolchains powering the app",
            palette = palette
        ) {
            val stackRows = listOf(
                "Language" to "Kotlin 2.2.10",
                "UI Framework" to "Jetpack Compose & Material 3",
                "Core Engine" to "yt-dlp & FFmpeg Native Suite",
                "Background Engine" to "WorkManager & Kotlin Coroutines"
            )
            KeyValueCard(rows = stackRows, palette = palette)
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.accentContainer,
            border = BorderStroke(1.dp, palette.accentBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CodeDevGlyph(color = palette.accent, modifier = Modifier.size(18.dp))
                Text(
                    text = "Thank you for using Video Downloader. Feedback from the Me tab helps shape every release.",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = palette.onAccentContainer,
                    lineHeight = 18.sp
                )
            }
        }
    }
}

@Composable
private fun PrivacyPolicyContent(palette: DetailScreenPalette) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Privacy Guarantee Banner
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = palette.successContainer,
            border = BorderStroke(1.dp, palette.success.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.success.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    ShieldLockGlyph(
                        color = palette.success,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "On-device privacy guarantee",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.onSuccessContainer
                    )
                    Text(
                        text = "Downloads run locally on your device without personal profiling or ad tracking.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.onSuccessContainer.copy(alpha = 0.88f),
                        lineHeight = 18.sp
                    )
                }
            }
        }

        DetailSectionBlock(
            title = "Privacy commitments",
            subtitle = "How media files, links, and permissions are handled",
            palette = palette
        ) {
            val commitments = listOf(
                "100% Local Processing" to "Media extraction, conversion, and merging run entirely on your Android device.",
                "Zero Ad Tracking" to "No third-party advertising SDKs, no ad identifiers, and no cross-app behavioral profiling.",
                "Direct Connections" to "Downloads connect directly from your device to media hosts without intermediary proxy servers.",
                "Local File Ownership" to "All downloaded video and audio files stay in your device's Downloads directory under your control.",
                "Minimal Permissions" to "Storage and notification permissions are strictly used for saving files and showing active download progress."
            )

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    commitments.forEachIndexed { index, (heading, body) ->
                        FeatureInfoRow(
                            title = heading,
                            description = body,
                            palette = palette
                        )
                        if (index < commitments.lastIndex) {
                            HorizontalDivider(
                                color = palette.divider,
                                thickness = 1.dp,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppVersionContent(palette: DetailScreenPalette) {
    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current

    val (versionName, versionCode) = remember(context, isPreview) {
        readAppVersionInfo(context, isPreview)
    }

    val deviceSummary = remember(isPreview) {
        if (isPreview) "Android 15 · Pixel 9 Pro" else "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.MODEL}"
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Version Hero Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.linearGradient(listOf(palette.accent, palette.accentEnd))),
                        contentAlignment = Alignment.Center
                    ) {
                        TagVersionGlyph(
                            color = palette.onAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Video Downloader",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Version $versionName · Build $versionCode",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.accent
                        )
                    }
                }

                HorizontalDivider(color = palette.divider, thickness = 1.dp)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Runtime environment",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                        Text(
                            text = deviceSummary,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = palette.textPrimary
                        )
                    }
                }
            }
        }

        // Components & Libraries Table
        DetailSectionBlock(
            title = "Components & libraries",
            subtitle = "Bundled media engines and UI dependencies",
            palette = palette
        ) {
            val componentRows = listOf(
                "yt-dlp Core Engine" to "Latest Release",
                "FFmpeg Merger" to "v0.19.0",
                "Jetpack Compose Material 3" to "2026.02",
                "Kotlin Coroutines" to "1.11.0",
                "Coil Image Loading" to "2.7.0"
            )
            KeyValueCard(rows = componentRows, palette = palette)
        }

        // Copy Diagnostic Info Button
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(role = Role.Button) {
                    copyDiagnosticsToClipboard(context, isPreview)
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                CopyGlyph(
                    color = palette.accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Copy build & device info",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.accent
                )
            }
        }
    }
}

@Composable
private fun DetailSectionBlock(
    title: String,
    subtitle: String,
    palette: DetailScreenPalette,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted
            )
        }
        content()
    }
}

@Composable
private fun IconBadgeTile(
    palette: DetailScreenPalette,
    highlighted: Boolean = false,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (highlighted) palette.accentContainer else palette.surfaceSubtle)
            .border(
                width = 1.dp,
                color = if (highlighted) palette.accentBorder else palette.border,
                shape = RoundedCornerShape(11.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun StorageOptionRow(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    palette: DetailScreenPalette,
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { selected = isSelected }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        IconBadgeTile(palette = palette, highlighted = isSelected, content = icon)

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (isSelected) palette.accent else palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted
            )
        }

        // Crisp Radio / Check Indicator
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (isSelected) palette.accent else Color.Transparent)
                .border(
                    width = if (isSelected) 0.dp else 1.5.dp,
                    color = if (isSelected) Color.Transparent else palette.border,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isSelected) {
                CheckGlyph(
                    color = palette.onAccent,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    palette: DetailScreenPalette,
    icon: @Composable () -> Unit,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        IconBadgeTile(palette = palette, highlighted = checked, content = icon)

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted,
                lineHeight = 16.sp
            )
        }

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent,
                uncheckedThumbColor = palette.textMuted,
                uncheckedTrackColor = palette.surfaceSubtle,
                uncheckedBorderColor = palette.border
            )
        )
    }
}

@Composable
private fun FeatureInfoRow(
    title: String,
    description: String,
    palette: DetailScreenPalette
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(palette.accentContainer),
            contentAlignment = Alignment.Center
        ) {
            CheckGlyph(
                color = palette.accent,
                modifier = Modifier.size(11.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun KeyValueCard(
    rows: List<Pair<String, String>>,
    palette: DetailScreenPalette
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            rows.forEachIndexed { index, (label, value) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                }
                if (index < rows.lastIndex) {
                    HorizontalDivider(
                        color = palette.divider,
                        thickness = 1.dp,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }
}

// ── Utility Helpers (Storage, Cache, Version & Diagnostics) ──

private data class DeviceStorageStats(
    val usedBytes: Long,
    val totalBytes: Long
)

private fun readInternalStorageStats(): DeviceStorageStats {
    return try {
        val statFs = StatFs(Environment.getDataDirectory().path)
        val total = statFs.totalBytes
        val free = statFs.availableBytes
        DeviceStorageStats(usedBytes = (total - free).coerceAtLeast(0L), totalBytes = total)
    } catch (_: Exception) {
        DeviceStorageStats(0L, 0L)
    }
}

private fun calculateDirectorySize(dir: File?): Long {
    if (dir == null || !dir.exists()) return 0L
    var total = 0L
    dir.listFiles()?.forEach { file ->
        total += if (file.isDirectory) calculateDirectorySize(file) else file.length()
    }
    return total
}

private fun clearCacheDirectory(dir: File?): Long {
    if (dir == null || !dir.exists()) return 0L
    val before = calculateDirectorySize(dir)
    dir.listFiles()?.forEach { child ->
        try {
            child.deleteRecursively()
        } catch (_: Exception) {
        }
    }
    val after = calculateDirectorySize(dir)
    return (before - after).coerceAtLeast(0L)
}

private fun formatBytesReadable(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytes >= gb -> String.format(Locale.ROOT, "%.1f GB", bytes / gb)
        bytes >= mb -> String.format(Locale.ROOT, "%.1f MB", bytes / mb)
        bytes >= kb -> String.format(Locale.ROOT, "%.0f KB", bytes / kb)
        else -> "$bytes B"
    }
}

private fun readAppVersionInfo(context: Context, isPreview: Boolean): Pair<String, Long> {
    if (isPreview) return "1.0.0" to 100L
    return try {
        val pkgInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        val name = pkgInfo.versionName ?: "1.0.0"
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.versionCode.toLong()
        }
        name to code
    } catch (_: Exception) {
        "1.0.0" to 100L
    }
}

private fun copyDiagnosticsToClipboard(context: Context, isPreview: Boolean) {
    val (verName, verCode) = readAppVersionInfo(context, isPreview)
    val info = buildString {
        appendLine("Video Downloader v$verName (Build $verCode)")
        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
        append("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
    }
    try {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("App Info", info))
        Toast.makeText(context, "Build info copied to clipboard", Toast.LENGTH_SHORT).show()
    } catch (_: Exception) {
        Toast.makeText(context, "Could not copy build info", Toast.LENGTH_SHORT).show()
    }
}

// ── Self-Contained Geometric Vector Glyphs (No material-icons-extended needed) ──

@Composable
private fun BackArrowGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(
            width = size.minDimension * 0.12f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.80f, size.height * 0.50f),
            end = Offset(size.width * 0.22f, size.height * 0.50f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round
        )
        val chevron = Path().apply {
            moveTo(size.width * 0.48f, size.height * 0.22f)
            lineTo(size.width * 0.20f, size.height * 0.50f)
            lineTo(size.width * 0.48f, size.height * 0.78f)
        }
        drawPath(path = chevron, color = color, style = stroke)
    }
}

@Composable
private fun CheckGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(
            width = size.minDimension * 0.16f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
        val path = Path().apply {
            moveTo(size.width * 0.16f, size.height * 0.52f)
            lineTo(size.width * 0.40f, size.height * 0.76f)
            lineTo(size.width * 0.84f, size.height * 0.26f)
        }
        drawPath(path = path, color = color, style = stroke)
    }
}

@Composable
private fun SettingsGearGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val strokeWidth = size.minDimension * 0.11f
        val innerR = size.minDimension * 0.18f
        val outerR = size.minDimension * 0.34f
        val toothOuter = size.minDimension * 0.45f

        drawCircle(color = color, radius = innerR, center = center, style = Stroke(width = strokeWidth))
        for (i in 0 until 8) {
            val angle = (i * 45.0) * (PI / 180.0)
            val start = Offset(
                x = center.x + (outerR * cos(angle)).toFloat(),
                y = center.y + (outerR * sin(angle)).toFloat()
            )
            val end = Offset(
                x = center.x + (toothOuter * cos(angle)).toFloat(),
                y = center.y + (toothOuter * sin(angle)).toFloat()
            )
            drawLine(color = color, start = start, end = end, strokeWidth = strokeWidth, cap = StrokeCap.Round)
        }
    }
}

@Composable
private fun SpeedBoltGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(
            width = size.minDimension * 0.11f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
        val path = Path().apply {
            moveTo(size.width * 0.56f, size.height * 0.12f)
            lineTo(size.width * 0.22f, size.height * 0.54f)
            lineTo(size.width * 0.50f, size.height * 0.54f)
            lineTo(size.width * 0.44f, size.height * 0.88f)
            lineTo(size.width * 0.78f, size.height * 0.46f)
            lineTo(size.width * 0.50f, size.height * 0.46f)
            close()
        }
        drawPath(path = path, color = color, style = stroke)
    }
}

@Composable
private fun FolderStorageGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(
            width = size.minDimension * 0.10f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
        val path = Path().apply {
            moveTo(size.width * 0.14f, size.height * 0.26f)
            lineTo(size.width * 0.40f, size.height * 0.26f)
            lineTo(size.width * 0.48f, size.height * 0.36f)
            lineTo(size.width * 0.86f, size.height * 0.36f)
            lineTo(size.width * 0.86f, size.height * 0.78f)
            lineTo(size.width * 0.14f, size.height * 0.78f)
            close()
        }
        drawPath(path = path, color = color, style = stroke)
    }
}

@Composable
private fun SdCardGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(
            width = size.minDimension * 0.10f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
        val path = Path().apply {
            moveTo(size.width * 0.32f, size.height * 0.14f)
            lineTo(size.width * 0.78f, size.height * 0.14f)
            lineTo(size.width * 0.78f, size.height * 0.86f)
            lineTo(size.width * 0.22f, size.height * 0.86f)
            lineTo(size.width * 0.22f, size.height * 0.30f)
            close()
        }
        drawPath(path = path, color = color, style = stroke)
        drawLine(color, Offset(size.width * 0.44f, size.height * 0.26f), Offset(size.width * 0.44f, size.height * 0.42f), stroke.width, StrokeCap.Round)
        drawLine(color, Offset(size.width * 0.58f, size.height * 0.26f), Offset(size.width * 0.58f, size.height * 0.42f), stroke.width, StrokeCap.Round)
    }
}

@Composable
private fun PlayPlayerGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(
            width = size.minDimension * 0.10f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.12f, size.height * 0.20f),
            size = Size(size.width * 0.76f, size.height * 0.60f),
            cornerRadius = CornerRadius(size.minDimension * 0.16f, size.minDimension * 0.16f),
            style = stroke
        )
        val tri = Path().apply {
            moveTo(size.width * 0.43f, size.height * 0.37f)
            lineTo(size.width * 0.65f, size.height * 0.50f)
            lineTo(size.width * 0.43f, size.height * 0.63f)
            close()
        }
        drawPath(path = tri, color = color)
    }
}

@Composable
private fun CloudUpdateGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(
            width = size.minDimension * 0.10f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
        drawLine(color, Offset(size.width * 0.50f, size.height * 0.16f), Offset(size.width * 0.50f, size.height * 0.66f), stroke.width, StrokeCap.Round)
        val arrow = Path().apply {
            moveTo(size.width * 0.32f, size.height * 0.48f)
            lineTo(size.width * 0.50f, size.height * 0.68f)
            lineTo(size.width * 0.68f, size.height * 0.48f)
        }
        drawPath(path = arrow, color = color, style = stroke)
        drawLine(color, Offset(size.width * 0.20f, size.height * 0.82f), Offset(size.width * 0.80f, size.height * 0.82f), stroke.width, StrokeCap.Round)
    }
}

@Composable
private fun ResetGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = size.minDimension * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val inset = size.minDimension * 0.18f
        drawArc(
            color = color,
            startAngle = -55f,
            sweepAngle = 285f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = Size(size.width - inset * 2, size.height - inset * 2),
            style = stroke
        )
        val tip = Path().apply {
            moveTo(size.width * 0.58f, size.height * 0.12f)
            lineTo(size.width * 0.74f, size.height * 0.24f)
            lineTo(size.width * 0.56f, size.height * 0.34f)
        }
        drawPath(path = tip, color = color, style = stroke)
    }
}

@Composable
private fun ClockTimerGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = size.minDimension * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(color = color, radius = size.minDimension * 0.36f, center = center, style = stroke)
        drawLine(color, center, Offset(center.x, size.height * 0.28f), stroke.width, StrokeCap.Round)
        drawLine(color, center, Offset(size.width * 0.68f, size.height * 0.58f), stroke.width, StrokeCap.Round)
    }
}

@Composable
private fun InfoCircleGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.10f
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(color = color, radius = size.minDimension * 0.38f, center = center, style = Stroke(width = strokeWidth))
        drawCircle(color = color, radius = size.minDimension * 0.06f, center = Offset(center.x, size.height * 0.33f))
        drawLine(color, Offset(center.x, size.height * 0.46f), Offset(center.x, size.height * 0.69f), strokeWidth, StrokeCap.Round)
    }
}

@Composable
private fun CodeDevGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = size.minDimension * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val left = Path().apply {
            moveTo(size.width * 0.36f, size.height * 0.28f)
            lineTo(size.width * 0.16f, size.height * 0.50f)
            lineTo(size.width * 0.36f, size.height * 0.72f)
        }
        val right = Path().apply {
            moveTo(size.width * 0.64f, size.height * 0.28f)
            lineTo(size.width * 0.84f, size.height * 0.50f)
            lineTo(size.width * 0.64f, size.height * 0.72f)
        }
        drawPath(left, color, style = stroke)
        drawPath(right, color, style = stroke)
    }
}

@Composable
private fun ShieldLockGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = size.minDimension * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val shield = Path().apply {
            moveTo(size.width * 0.50f, size.height * 0.12f)
            lineTo(size.width * 0.82f, size.height * 0.24f)
            lineTo(size.width * 0.82f, size.height * 0.52f)
            quadraticTo(size.width * 0.80f, size.height * 0.76f, size.width * 0.50f, size.height * 0.88f)
            quadraticTo(size.width * 0.20f, size.height * 0.76f, size.width * 0.18f, size.height * 0.52f)
            lineTo(size.width * 0.18f, size.height * 0.24f)
            close()
        }
        drawPath(shield, color, style = stroke)
    }
}

@Composable
private fun TagVersionGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = size.minDimension * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val tag = Path().apply {
            moveTo(size.width * 0.18f, size.height * 0.18f)
            lineTo(size.width * 0.52f, size.height * 0.18f)
            lineTo(size.width * 0.84f, size.height * 0.50f)
            lineTo(size.width * 0.50f, size.height * 0.84f)
            lineTo(size.width * 0.18f, size.height * 0.52f)
            close()
        }
        drawPath(tag, color, style = stroke)
        drawCircle(color = color, radius = size.minDimension * 0.06f, center = Offset(size.width * 0.35f, size.height * 0.35f))
    }
}

@Composable
private fun CopyGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = size.minDimension * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.34f, size.height * 0.34f),
            size = Size(size.width * 0.52f, size.height * 0.52f),
            cornerRadius = CornerRadius(size.minDimension * 0.10f, size.minDimension * 0.10f),
            style = stroke
        )
        val back = Path().apply {
            moveTo(size.width * 0.24f, size.height * 0.64f)
            lineTo(size.width * 0.16f, size.height * 0.64f)
            lineTo(size.width * 0.16f, size.height * 0.16f)
            lineTo(size.width * 0.64f, size.height * 0.16f)
            lineTo(size.width * 0.64f, size.height * 0.24f)
        }
        drawPath(back, color, style = stroke)
    }
}

@Preview(showBackground = true)
@Composable
fun SettingsPageContentPreview() {
    com.example.videodownloader.ui.theme.VideoDownloaderTheme {
        FullDetailPage(type = "settings", onBack = {})
    }
}
