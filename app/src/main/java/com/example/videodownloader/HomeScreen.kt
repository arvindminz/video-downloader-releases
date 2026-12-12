package com.example.videodownloader

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import java.net.URLEncoder

/**
 * Cohesive WCAG AA accessible color tokens for HomeScreenContent,
 * harmonized with MeScreen's Cool Slate + Deep Sapphire Cobalt system.
 */
@Immutable
private data class HomeScreenPalette(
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
    val error: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val badgeAlert: Color
)

private val LightHomePalette = HomeScreenPalette(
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
    error = Color(0xFFB91C1C),
    errorContainer = Color(0xFFFEF2F2),
    onErrorContainer = Color(0xFF991B1B),
    badgeAlert = Color(0xFFDC2626)
)

private val DarkHomePalette = HomeScreenPalette(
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
    error = Color(0xFFF87171),
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = Color(0xFFFECACA),
    badgeAlert = Color(0xFFF87171)
)

@Composable
private fun rememberHomePalette(): HomeScreenPalette {
    val app = rememberAppAccentPalette()
    return remember(app) {
        HomeScreenPalette(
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
            error = app.danger,
            errorContainer = app.dangerContainer,
            onErrorContainer = if (app.isDark) Color(0xFFFECACA) else Color(0xFF991B1B),
            badgeAlert = app.danger
        )
    }
}

private enum class SiteShortcutKind {
    YOUTUBE,
    WHATSAPP,
    INSTAGRAM,
    FACEBOOK,
    WEB
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreenContent(
    currentUrl: String,
    onUrlChange: (String) -> Unit,
    videoInfo: VideoInfo?,
    isLoading: Boolean,
    errorMessage: String?,
    onFetchFormats: (String) -> Unit,
    onFormatSelected: (MediaFormat) -> Unit,
    onPlaylistDownloadSelected: (List<PlaylistItem>, MediaFormat, Boolean) -> Unit,
    onReset: () -> Unit,
    onOpenBrowser: (String) -> Unit,
    onPlayVideo: (TrendingVideo) -> Unit = {},
    onOpenSearchOverlay: () -> Unit = {},
    onOpenWhatsAppStatusSaver: () -> Unit = {}
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val palette = rememberHomePalette()

    var selectedCategory by remember { mutableStateOf("All") }
    var feedVideos by remember { mutableStateOf(TrendingFeedRepository.defaultTrendingList) }
    var isFetchingMore by remember { mutableStateOf(false) }
    var pageCount by remember { mutableIntStateOf(1) }

    val lazyListState = rememberLazyListState()

    val categories = remember {
        listOf(
            "Shorts" to true,
            "All" to false,
            "Music" to false,
            "Romantic Music" to false,
            "Emotional Music" to false,
            "Lo-Fi" to false
        )
    }

    LaunchedEffect(selectedCategory) {
        pageCount = 1
        val list = TrendingFeedRepository.getTrendingVideos(context, selectedCategory)
        feedVideos = list
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val totalItems = lazyListState.layoutInfo.totalItemsCount
            val lastVisibleItem = lazyListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            totalItems > 0 && lastVisibleItem >= totalItems - 2
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore && !isFetchingMore && !isLoading && errorMessage == null && videoInfo == null) {
            isFetchingMore = true
            val nextPage = pageCount + 1
            val newBatch = TrendingFeedRepository.loadMoreVideos(context, selectedCategory, nextPage)
            if (newBatch.isNotEmpty()) {
                val existingIds = feedVideos.map { it.id }.toSet()
                val distinctNew = newBatch.filterNot { existingIds.contains(it.id) }
                feedVideos = feedVideos + distinctNew
                pageCount = nextPage
            }
            isFetchingMore = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
    ) {
        // ── Compact Sticky Header: Search / URL Bar + Category Filter Strip ──
        Surface(
            color = palette.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Search / URL Input Field with Clickable Search Overlay Trigger
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    OutlinedTextField(
                        value = currentUrl,
                        onValueChange = onUrlChange,
                        placeholder = {
                            Text(
                                text = "paste video URL",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = palette.textPrimary
                        ),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search",
                                tint = palette.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = if (currentUrl.isNotEmpty()) {
                            {
                                IconButton(
                                    onClick = {
                                        onUrlChange("")
                                        onReset()
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear text",
                                        tint = palette.textMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        } else null,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Go
                        ),
                        keyboardActions = KeyboardActions(
                            onGo = {
                                keyboardController?.hide()
                                focusManager.clearFocus()
                                if (currentUrl.isNotBlank()) {
                                    onFetchFormats(currentUrl)
                                }
                            }
                        ),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = palette.surface,
                            unfocusedContainerColor = palette.surfaceSubtle,
                            focusedBorderColor = palette.accent,
                            unfocusedBorderColor = palette.border,
                            cursorColor = palette.accent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                    )

                    // Preserves click-to-open Search Overlay while leaving clear button accessible when text is present
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .then(if (currentUrl.isNotEmpty()) Modifier.padding(end = 48.dp) else Modifier)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(role = Role.Button) { onOpenSearchOverlay() }
                            .semantics {
                                contentDescription = "Open search overlay"
                            }
                    )
                }

                // Category Filter Bar (Interactive Tabs)
//                LazyRow(
//                    contentPadding = PaddingValues(horizontal = 16.dp),
//                    horizontalArrangement = Arrangement.spacedBy(8.dp),
//                    modifier = Modifier.fillMaxWidth()
//                ) {
//                    items(categories) { (category, hasBadge) ->
//                        val isSelected = category == selectedCategory
//                        Surface(
//                            shape = RoundedCornerShape(12.dp),
//                            color = if (isSelected) palette.accent else palette.surfaceSubtle,
//                            border = if (isSelected) null else BorderStroke(1.dp, palette.border),
//                            modifier = Modifier
//                                .heightIn(min = 38.dp)
//                                .clip(RoundedCornerShape(12.dp))
//                                .semantics {
//                                    selected = isSelected
//                                }
//                                .clickable(role = Role.Tab) {
//                                    selectedCategory = category
//                                }
//                        ) {
//                            Row(
//                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
//                                verticalAlignment = Alignment.CenterVertically,
//                                horizontalArrangement = Arrangement.spacedBy(6.dp)
//                            ) {
//                                if (category == "Shorts") {
//                                    ShortsBoltGlyph(
//                                        color = if (isSelected) palette.onAccent else palette.accent,
//                                        modifier = Modifier.size(14.dp)
//                                    )
//                                }
//                                Text(
//                                    text = category,
//                                    style = MaterialTheme.typography.labelLarge,
//                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
//                                    color = if (isSelected) palette.onAccent else palette.textSecondary,
//                                    maxLines = 1
//                                )
//                                if (hasBadge && !isSelected) {
//                                    Box(
//                                        modifier = Modifier
//                                            .size(6.dp)
//                                            .clip(CircleShape)
//                                            .background(palette.badgeAlert)
//                                    )
//                                }
//                            }
//                        }
//                    }
//                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = palette.border)

        // ── Main Content Area: Loading, Error, Fetched Formats, or Trending Video Feed ──
        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(horizontal = 32.dp, vertical = 28.dp)
                        ) {
                            CircularProgressIndicator(
                                color = palette.accent,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "Fetching video details",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Checking available resolutions and audio tracks…",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            errorMessage != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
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
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.errorContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Warning,
                                    contentDescription = "Error",
                                    tint = palette.error,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Text(
                                text = "Could not load video",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = onReset,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.accent,
                                    contentColor = palette.onAccent
                                )
                            ) {
                                Text("Clear", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            videoInfo != null -> {
                val isCollection = videoInfo.isPlaylist || videoInfo.isRadio || videoInfo.playlistItems.isNotEmpty()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isCollection) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Playlist download options",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = palette.surface,
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(role = Role.Button, onClick = onReset)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear",
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Clear",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                        }

                        PlaylistDetailsContent(
                            videoInfo = videoInfo,
                            onDownloadSelected = onPlaylistDownloadSelected,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        VideoDetailsContent(
                            videoInfo = videoInfo,
                            onFormatSelected = onFormatSelected,
                            onClear = onReset,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            else -> {
                val clipboardManager = LocalClipboardManager.current
                val clipboardLink = remember(currentUrl) {
                    val clip = clipboardManager.getText()?.text?.trim().orEmpty()
                    if (clip.startsWith("http://", ignoreCase = true) || clip.startsWith("https://", ignoreCase = true)) {
                        clip
                    } else null
                }

                LazyColumn(
                    state = lazyListState,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Smart 1-Tap Clipboard URL Detector Card
                    if (!clipboardLink.isNullOrBlank()) {
                        item(key = "clipboard_banner") {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = palette.accentContainer,
                                border = BorderStroke(1.dp, palette.accentBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable(role = Role.Button) {
                                        onUrlChange(clipboardLink)
                                        onFetchFormats(clipboardLink)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(palette.accent),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        HomeDownloadGlyph(
                                            color = palette.onAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Copied link ready to fetch",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.onAccentContainer
                                        )
                                        Text(
                                            text = clipboardLink,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.onAccentContainer.copy(alpha = 0.8f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "Fetch",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.accent
                                    )
                                }
                            }
                        }
                    }

                    // Quick Access Supported Sites Card
                    item(key = "quick_site_shortcuts") {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = palette.surface,
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Quick access",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textSecondary,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    VectorSiteShortcutItem(
                                        kind = SiteShortcutKind.YOUTUBE,
                                        label = "YouTube",
                                        brandColor = Color(0xFFDC2626),
                                        palette = palette,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onOpenBrowser("https://m.youtube.com") }
                                    )
                                    VectorSiteShortcutItem(
                                        kind = SiteShortcutKind.WHATSAPP,
                                        label = "WhatsApp Status Saver",
                                        brandColor = Color(0xFF16A34A),
                                        palette = palette,
                                        modifier = Modifier.weight(1f),
                                        onClick = onOpenWhatsAppStatusSaver
                                    )
                                    VectorSiteShortcutItem(
                                        kind = SiteShortcutKind.INSTAGRAM,
                                        label = "Instagram",
                                        brandColor = Color(0xFFDB2777),
                                        palette = palette,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onOpenBrowser("https://www.instagram.com") }
                                    )
                                    VectorSiteShortcutItem(
                                        kind = SiteShortcutKind.FACEBOOK,
                                        label = "Facebook",
                                        brandColor = Color(0xFF1D4ED8),
                                        palette = palette,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onOpenBrowser("https://m.facebook.com") }
                                    )
                                    VectorSiteShortcutItem(
                                        kind = SiteShortcutKind.WEB,
                                        label = "Browser",
                                        brandColor = palette.accent,
                                        palette = palette,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onOpenBrowser("https://www.google.com") }
                                    )
                                }
                            }
                        }
                    }

                    // Clean Paste & Download Guide Card
                    item(key = "home_guide_card") {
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
                                Text(
                                    text = "Ready to download",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "Paste any video or playlist link above, browse with the built-in browser, or share directly from YouTube, Instagram, and 1,000+ sites.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    lineHeight = 19.sp
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = onOpenSearchOverlay,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = palette.accent,
                                            contentColor = palette.onAccent
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Paste Link", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { onOpenBrowser("https://m.youtube.com") },
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, palette.border),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Open Browser", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SiteShortcutItem(
    iconText: String,
    label: String,
    bgColor: Color,
    onClick: () -> Unit
) {
    val palette = rememberHomePalette()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(bgColor),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = iconText,
                fontSize = 18.sp,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textPrimary,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun VectorSiteShortcutItem(
    kind: SiteShortcutKind,
    label: String,
    brandColor: Color,
    palette: HomeScreenPalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(brandColor.copy(alpha = 0.12f))
                .border(1.dp, brandColor.copy(alpha = 0.24f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            SiteBrandGlyph(
                kind = kind,
                color = brandColor,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp),
            fontWeight = FontWeight.Medium,
            color = palette.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun TrendingVideoCard(
    video: TrendingVideo,
    onVideoClick: () -> Unit,
    onDirectDownload: () -> Unit,
    onShare: () -> Unit
) {
    val palette = rememberHomePalette()
    TrendingVideoCard(
        video = video,
        palette = palette,
        onVideoClick = onVideoClick,
        onDirectDownload = onDirectDownload,
        onShare = onShare
    )
}

@Composable
private fun TrendingVideoCard(
    video: TrendingVideo,
    palette: HomeScreenPalette,
    onVideoClick: () -> Unit,
    onDirectDownload: () -> Unit,
    onShare: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClick = onVideoClick)
    ) {
        Column {
            // ── 16:9 Media Thumbnail with Measured Contrast Scrim ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(palette.surfaceSubtle)
            ) {
                AsyncImage(
                    model = video.thumbnailUrl,
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Measured bottom scrim for high-contrast overlay text across all thumbnails
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Transparent,
                                    0.55f to Color.Transparent,
                                    1.0f to Color(0xCC0B1120)
                                )
                            )
                        )
                )

                // Centered Frosted Play Affordance
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .align(Alignment.Center)
                        .clip(CircleShape)
                        .background(Color(0x990F172A))
                        .border(1.5.dp, Color.White.copy(alpha = 0.72f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Play ${video.title}",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }

                // Bottom-Left Views Count
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xCC0F172A),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp)
                ) {
                    Text(
                        text = video.viewsText,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                // Bottom-Right Duration Timestamp
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xE60F172A),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp)
                ) {
                    Text(
                        text = video.durationText,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // ── Card Details & Actions Row ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Channel Avatar
                AsyncImage(
                    model = video.channelAvatarUrl,
                    contentDescription = video.channelName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(palette.surfaceSubtle)
                        .border(1.dp, palette.border, CircleShape)
                )

                Spacer(modifier = Modifier.width(12.dp))

                // Video Title & Clean Unboxed Channel Metadata
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 20.sp
                    )
                    Text(
                        text = "${video.channelName} · ${video.uploadedAgo}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Accessible 44dp Direct Download Action Button
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.accentContainer)
                        .border(1.dp, palette.accentBorder, RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClick = onDirectDownload)
                        .semantics {
                            contentDescription = "Download ${video.title}"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    HomeDownloadGlyph(
                        color = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                // Accessible Share / More Action Button
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.size(42.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Share ${video.title}",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Self-contained geometric vector glyphs so HomeScreen requires no extra
 * icon dependencies beyond material-icons-core.
 */
@Composable
private fun HomeDownloadGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.11f
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val cx = size.width / 2f

        drawLine(
            color = color,
            start = Offset(cx, size.height * 0.16f),
            end = Offset(cx, size.height * 0.64f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
        val head = Path().apply {
            moveTo(size.width * 0.28f, size.height * 0.45f)
            lineTo(cx, size.height * 0.66f)
            lineTo(size.width * 0.72f, size.height * 0.45f)
        }
        drawPath(path = head, color = color, style = stroke)
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.16f, size.height * 0.78f),
            size = Size(size.width * 0.68f, size.height * 0.10f),
            cornerRadius = CornerRadius(strokeWidth, strokeWidth)
        )
    }
}

@Composable
private fun ShortsBoltGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val bolt = Path().apply {
            moveTo(size.width * 0.56f, size.height * 0.08f)
            lineTo(size.width * 0.20f, size.height * 0.54f)
            lineTo(size.width * 0.48f, size.height * 0.54f)
            lineTo(size.width * 0.42f, size.height * 0.92f)
            lineTo(size.width * 0.80f, size.height * 0.44f)
            lineTo(size.width * 0.52f, size.height * 0.44f)
            close()
        }
        drawPath(path = bolt, color = color)
    }
}

@Composable
private fun SiteBrandGlyph(
    kind: SiteShortcutKind,
    color: Color,
    modifier: Modifier = Modifier
) {
    val iconRes = when (kind) {
        SiteShortcutKind.YOUTUBE -> R.drawable.youtube
        SiteShortcutKind.WHATSAPP -> R.drawable.whatsapp
        SiteShortcutKind.INSTAGRAM -> R.drawable.instagram
        SiteShortcutKind.FACEBOOK -> R.drawable.facebook
        SiteShortcutKind.WEB -> R.drawable.browser
    }

    androidx.compose.foundation.Image(
        painter = painterResource(id = iconRes),
        contentDescription = kind.name,
        modifier = modifier.size(24.dp)
    )
}

@Preview(showBackground = true)
@Composable
fun HomeScreenPreview() {
    com.example.videodownloader.ui.theme.VideoDownloaderTheme {
        HomeScreenContent(
            currentUrl = "",
            onUrlChange = {},
            videoInfo = null,
            isLoading = false,
            errorMessage = null,
            onFetchFormats = {},
            onFormatSelected = {},
            onPlaylistDownloadSelected = { _, _, _ -> },
            onReset = {},
            onOpenBrowser = {},
            onPlayVideo = {},
            onOpenSearchOverlay = {}
        )
    }
}