package com.example.videodownloader

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.videodownloader.ui.theme.VideoDownloaderTheme
import org.json.JSONArray

object SearchHistoryManager {
    private const val PREFS_NAME = "search_history_prefs"
    private const val KEY_HISTORY = "history_list"

    fun getHistory(context: Context): List<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val jsonString = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return try {
            val array = JSONArray(jsonString)
            val list = mutableListOf<String>()
            for (i in 0 until array.length()) {
                val entry = array.optString(i, "").trim()
                if (entry.isNotEmpty()) list.add(entry)
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun addHistory(context: Context, item: String) {
        val cleaned = item.trim()
        if (cleaned.isBlank()) return
        val current = getHistory(context).toMutableList()
        current.remove(cleaned)
        current.add(0, cleaned)
        val trimmed = current.take(12)

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val array = JSONArray(trimmed)
        prefs.edit().putString(KEY_HISTORY, array.toString()).apply()
    }

    fun removeHistoryItem(context: Context, item: String) {
        val current = getHistory(context).toMutableList()
        current.remove(item)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val array = JSONArray(current)
        prefs.edit().putString(KEY_HISTORY, array.toString()).apply()
    }

    fun clearHistory(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove(KEY_HISTORY).apply()
    }
}

private data class QuickSearchSite(
    val label: String,
    val url: String
)

private val QuickSites = listOf(
    QuickSearchSite("YouTube", "https://m.youtube.com"),
    QuickSearchSite("Instagram", "https://www.instagram.com"),
    QuickSearchSite("TikTok", "https://www.tiktok.com"),
    QuickSearchSite("Facebook", "https://m.facebook.com"),
    QuickSearchSite("X / Twitter", "https://x.com"),
    QuickSearchSite("Vimeo", "https://vimeo.com")
)

@Composable
fun SearchOverlayScreen(
    initialInput: String,
    onSearchExecute: (String) -> Unit,
    onBack: () -> Unit
) {
    val palette = rememberAppAccentPalette()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val clipboardManager = LocalClipboardManager.current
    val focusRequester = remember { FocusRequester() }

    var searchText by remember { mutableStateOf(initialInput) }
    var historyList by remember { mutableStateOf(SearchHistoryManager.getHistory(context)) }

    // Detect if the clipboard already has a valid HTTP/HTTPS link for 1-tap fetching
    val clipboardUrl = remember {
        val clip = clipboardManager.getText()?.text?.trim().orEmpty()
        if ((clip.startsWith("http://", ignoreCase = true) || clip.startsWith("https://", ignoreCase = true)) &&
            clip != initialInput.trim()
        ) clip else null
    }

    fun submitQuery(raw: String) {
        val cleaned = raw.trim()
        if (cleaned.isBlank()) return
        keyboardController?.hide()
        focusManager.clearFocus()
        SearchHistoryManager.addHistory(context, cleaned)
        historyList = SearchHistoryManager.getHistory(context)
        onSearchExecute(cleaned)
    }

    BackHandler {
        onBack()
    }

    LaunchedEffect(Unit) {
        try {
            focusRequester.requestFocus()
        } catch (_: Exception) {
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .verticalScroll(rememberScrollState())
    ) {
        // ── Tactile Back + Search Input Header ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                    SearchBackGlyph(color = palette.textPrimary)
                }
            }

            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                placeholder = {
                    Text(
                        text = "Paste link or search web",
                        fontSize = 13.sp,
                        color = palette.textMuted
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Search
                ),
                keyboardActions = KeyboardActions(
                    onSearch = { submitQuery(searchText) }
                ),
                trailingIcon = {
                    if (searchText.isNotEmpty()) {
                        IconButton(onClick = { searchText = "" }) {
                            SearchCloseGlyph(color = palette.textMuted)
                        }
                    } else {
                        IconButton(onClick = { submitQuery(searchText) }) {
                            SearchLensGlyph(color = palette.accent)
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                    focusedContainerColor = palette.surface,
                    unfocusedContainerColor = palette.surface,
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.border,
                    cursorColor = palette.accent
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .focusRequester(focusRequester)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // ── Primary Fetch + Dynamic Paste / Clear Row ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(palette.gradientBrush)
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        submitQuery(searchText)
                    },
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    SearchLensGlyph(color = palette.onAccent)
                    Text(
                        text = "Fetch Video",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.onAccent
                    )
                }
            }

            if (searchText.isBlank()) {
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = palette.accentContainer,
                    border = BorderStroke(1.dp, palette.accentBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .clickable {
                            val pastedText = clipboardManager.getText()?.text?.trim()
                            if (!pastedText.isNullOrBlank()) {
                                searchText = pastedText
                                submitQuery(pastedText)
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        SearchPasteGlyph(color = palette.onAccentContainer)
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = "Paste & Go",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.onAccentContainer
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .clickable { searchText = "" }
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        SearchCloseGlyph(color = palette.textPrimary)
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = "Clear",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                    }
                }
            }
        }

        // ── Smart Clipboard Link Detector Card ──
        if (!clipboardUrl.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.accentContainer,
                border = BorderStroke(1.dp, palette.accentBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        searchText = clipboardUrl
                        submitQuery(clipboardUrl)
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.accent),
                        contentAlignment = Alignment.Center
                    ) {
                        SearchLinkGlyph(color = palette.onAccent)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Link detected in clipboard",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.onAccentContainer
                        )
                        Text(
                            text = clipboardUrl,
                            fontSize = 11.5.sp,
                            color = palette.onAccentContainer.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Fetch",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.accentText
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // ── Quick Supported Sites Grid ──
        Text(
            text = "QUICK OPEN",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickSites.chunked(3).forEach { rowSites ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowSites.forEach { site ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.surface,
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { submitQuery(site.url) }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 11.dp)
                            ) {
                                Text(
                                    text = site.label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // ── Recent Searches & Links ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "RECENT SEARCHES",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = palette.textMuted
            )
            if (historyList.isNotEmpty()) {
                Text(
                    text = "Clear all",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.danger,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            SearchHistoryManager.clearHistory(context)
                            historyList = emptyList()
                        }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (historyList.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Your recent links and searches will appear here.",
                    fontSize = 12.5.sp,
                    color = palette.textMuted,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp)
                )
            }
        } else {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    historyList.forEachIndexed { index, historyItem ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    searchText = historyItem
                                    submitQuery(historyItem)
                                }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SearchClockGlyph(color = palette.textMuted)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = historyItem,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        SearchHistoryManager.removeHistoryItem(context, historyItem)
                                        historyList = SearchHistoryManager.getHistory(context)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                SearchCloseGlyph(color = palette.textMuted, sizeDp = 12)
                            }
                        }
                        if (index < historyList.lastIndex) {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = palette.divider,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// ── Self-Contained Crisp Vector Glyphs ──

@Composable
private fun SearchBackGlyph(color: Color) {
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
private fun SearchLensGlyph(color: Color) {
    Canvas(modifier = Modifier.size(17.dp)) {
        val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        val r = size.width * 0.28f
        val center = Offset(size.width * 0.44f, size.height * 0.44f)
        drawCircle(color, r, center, style = stroke)
        drawLine(
            color = color,
            start = Offset(center.x + r * 0.72f, center.y + r * 0.72f),
            end = Offset(size.width * 0.86f, size.height * 0.86f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun SearchCloseGlyph(color: Color, sizeDp: Int = 15) {
    Canvas(modifier = Modifier.size(sizeDp.dp)) {
        val stroke = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round)
        val pad = size.width * 0.22f
        drawLine(color, Offset(pad, pad), Offset(size.width - pad, size.height - pad), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(color, Offset(size.width - pad, pad), Offset(pad, size.height - pad), strokeWidth = stroke.width, cap = StrokeCap.Round)
    }
}

@Composable
private fun SearchPasteGlyph(color: Color) {
    Canvas(modifier = Modifier.size(16.dp)) {
        val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.18f, size.height * 0.24f),
            size = Size(size.width * 0.64f, size.height * 0.64f),
            cornerRadius = CornerRadius(2.5.dp.toPx()),
            style = stroke
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.34f, size.height * 0.12f),
            size = Size(size.width * 0.32f, size.height * 0.18f),
            cornerRadius = CornerRadius(1.5.dp.toPx()),
            style = stroke
        )
    }
}

@Composable
private fun SearchLinkGlyph(color: Color) {
    Canvas(modifier = Modifier.size(17.dp)) {
        val stroke = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round)
        drawLine(color, Offset(size.width * 0.36f, size.height * 0.50f), Offset(size.width * 0.64f, size.height * 0.50f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawArc(color, 90f, 180f, false, Offset(size.width * 0.12f, size.height * 0.30f), Size(size.width * 0.38f, size.height * 0.40f), style = stroke)
        drawArc(color, -90f, 180f, false, Offset(size.width * 0.50f, size.height * 0.30f), Size(size.width * 0.38f, size.height * 0.40f), style = stroke)
    }
}

@Composable
private fun SearchClockGlyph(color: Color) {
    Canvas(modifier = Modifier.size(15.dp)) {
        val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(color, size.width * 0.38f, c, style = stroke)
        drawLine(color, c, Offset(c.x, size.height * 0.28f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(color, c, Offset(size.width * 0.66f, c.y), strokeWidth = stroke.width, cap = StrokeCap.Round)
    }
}

@Preview(showBackground = true)
@Composable
fun SearchOverlayScreenPreview() {
    VideoDownloaderTheme {
        SearchOverlayScreen(
            initialInput = "https://youtu.be/sample",
            onSearchExecute = {},
            onBack = {}
        )
    }
}
