package com.example.videodownloader

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

private const val MOBILE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

private const val BROWSER_HOME_URL = "about:home"
private const val BROWSER_PREFS_NAME = "chrome_browser_prefs"
private const val KEY_BOOKMARKS = "bookmarks_json"
private const val KEY_HISTORY = "history_json"
private const val KEY_COOKIES_ENABLED = "cookies_enabled"
private const val KEY_THIRD_PARTY_COOKIES = "third_party_cookies"
private const val KEY_JS_ENABLED = "js_enabled"
private const val KEY_BLOCK_POPUPS = "block_popups"
private const val KEY_AD_BLOCK_ENABLED = "ad_block_enabled"
private const val KEY_DARK_WEB_MODE = "dark_web_mode"
private const val KEY_SEARCH_ENGINE = "search_engine"
private const val KEY_TEXT_ZOOM = "text_zoom"

private enum class BrowserSearchEngine(val displayName: String, val searchPrefix: String) {
    GOOGLE("Google", "https://www.google.com/search?q="),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q="),
    BING("Bing", "https://www.bing.com/search?q="),
    YOUTUBE("YouTube", "https://m.youtube.com/results?search_query=")
}

private data class QuickDialSite(
    val label: String,
    val badge: String,
    val url: String,
    val tintHex: Long
)

private val BROWSER_QUICK_DIAL_SITES = listOf(
    QuickDialSite("YouTube", "YT", "https://m.youtube.com", 0xFFDC2626),
    QuickDialSite("Instagram", "IG", "https://www.instagram.com", 0xFFE1306C),
    QuickDialSite("Facebook", "FB", "https://m.facebook.com", 0xFF1877F2),
    QuickDialSite("X / Twitter", "X", "https://x.com", 0xFF1E293B),
    QuickDialSite("TikTok", "TT", "https://www.tiktok.com", 0xFF0F172A),
    QuickDialSite("Reddit", "RD", "https://www.reddit.com", 0xFFFF4500),
    QuickDialSite("Vimeo", "VM", "https://vimeo.com", 0xFF1AB7EA),
    QuickDialSite("Google", "G", "https://www.google.com", 0xFF2563EB)
)

private val AD_BLOCK_HOST_KEYWORDS = listOf(
    "doubleclick.net",
    "googlesyndication.com",
    "googleadservices.com",
    "adservice.google.com",
    "pagead2.googlesyndication.com",
    "ads.pubmatic.com",
    "adnxs.com",
    "taboola.com",
    "outbrain.com",
    "popads.net",
    "popcash.net",
    "propellerads.com",
    "exoclick.com",
    "mgid.com",
    "revcontent.com",
    "criteo.com",
    "rubiconproject.com",
    "openx.net",
    "amazon-adsystem.com",
    "scorecardresearch.com",
    "hotjar.com",
    "quantserve.com"
)

private fun isAdOrTrackerHost(host: String?): Boolean {
    if (host.isNullOrBlank()) return false
    val lower = host.lowercase(Locale.ROOT)
    return AD_BLOCK_HOST_KEYWORDS.any { keyword ->
        lower == keyword || lower.endsWith(".$keyword")
    }
}

private fun isSniffableVideoRequest(url: String): Boolean {
    val lower = url.lowercase(Locale.ROOT)
    return lower.contains(".mp4") ||
            lower.contains(".m3u8") ||
            lower.contains(".mpd") ||
            lower.contains(".webm") ||
            (lower.contains("googlevideo.com/videoplayback") && lower.contains("mime=video"))
}

private const val FORCE_DARK_WEB_JS = """
(function() {
  var id = '__vd_dark_mode_style__';
  if (!document.getElementById(id)) {
    var s = document.createElement('style');
    s.id = id;
    s.textContent = 'html { filter: invert(0.92) hue-rotate(180deg) !important; background: #111 !important; } img, video, picture, canvas, iframe { filter: invert(1) hue-rotate(180deg) !important; }';
    (document.head || document.documentElement).appendChild(s);
  }
})();
"""

private const val REMOVE_DARK_WEB_JS = """
(function() {
  var s = document.getElementById('__vd_dark_mode_style__');
  if (s && s.parentNode) s.parentNode.removeChild(s);
})();
"""

/**
 * Injected real-time SPA + DOM + HTML5 <video> watcher.
 * Notifies AndroidVideoDetector.onVideoState(json) immediately whenever a video appears,
 * plays, changes (YouTube SPA navigation / Instagram Reels scroll), or disappears.
 */
private const val AUTO_VIDEO_WATCHER_JS = """
(function() {
  if (window.__vdVideoWatcherInstalled) {
    if (typeof window.__vdScanVideos === 'function') window.__vdScanVideos();
    return;
  }
  window.__vdVideoWatcherInstalled = true;
  var lastPayload = '';

  window.__vdScanVideos = function() {
    try {
      var href = window.location.href || '';
      var host = (window.location.hostname || '').toLowerCase();
      var path = (window.location.pathname || '').toLowerCase();
      var search = window.location.search || '';
      var title = document.title || '';
      var resolvedUrl = href;
      var hasVideo = false;
      var sources = [];

      var isYtHost = host === 'youtube.com' || host.endsWith('.youtube.com') || host === 'youtu.be';
      if (isYtHost) {
        var hasSpecificYtRoute =
          (path.indexOf('/watch') === 0 && search.indexOf('v=') !== -1) ||
          path.indexOf('/shorts/') === 0 ||
          path.indexOf('/live/') === 0 ||
          path.indexOf('/playlist') === 0 ||
          (host === 'youtu.be' && path.length > 1);
        if (hasSpecificYtRoute) {
          resolvedUrl = href;
          hasVideo = true;
          sources.push(href);
        } else {
          var player = document.getElementById('movie_player');
          if (player) {
            var pState = typeof player.getPlayerState === 'function' ? player.getPlayerState() : -1;
            var pUrl = typeof player.getVideoUrl === 'function' ? player.getVideoUrl() : '';
            var vData = typeof player.getVideoData === 'function' ? player.getVideoData() : null;
            if (pUrl && (pUrl.indexOf('v=') !== -1 || pUrl.indexOf('/shorts/') !== -1) && pState !== -1 && pState !== 5) {
              resolvedUrl = pUrl;
              hasVideo = true;
              sources.push(pUrl);
            } else if (vData && vData.video_id && pState === 1) {
              resolvedUrl = 'https://www.youtube.com/watch?v=' + vData.video_id;
              hasVideo = true;
              sources.push(resolvedUrl);
            }
          }
          if (!hasVideo) {
            var activeWatch = document.querySelector('ytm-watch[video-id], ytd-watch-flexy[video-id]');
            if (activeWatch) {
              var vid = activeWatch.getAttribute('video-id');
              if (vid) {
                resolvedUrl = 'https://www.youtube.com/watch?v=' + vid;
                hasVideo = true;
                sources.push(resolvedUrl);
              }
            }
          }
        }
      } else {
        var routeLooksLikeVideo =
          (host.indexOf('instagram.com') !== -1 && (path.indexOf('/reel/') !== -1 || path.indexOf('/reels/') !== -1 || path.indexOf('/p/') !== -1 || path.indexOf('/tv/') !== -1)) ||
          ((host.indexOf('facebook.com') !== -1 || host.indexOf('fb.watch') !== -1) && (path.indexOf('/reel') !== -1 || path.indexOf('/watch') !== -1 || path.indexOf('/videos') !== -1 || path.indexOf('/share/r/') !== -1 || path.indexOf('/share/v/') !== -1 || host.indexOf('fb.watch') !== -1)) ||
          (host.indexOf('tiktok.com') !== -1 && (path.indexOf('/video/') !== -1 || path.indexOf('/t/') !== -1)) ||
          ((host.indexOf('twitter.com') !== -1 || host.indexOf('x.com') !== -1) && path.indexOf('/status/') !== -1) ||
          (host.indexOf('vimeo.com') !== -1 && /\/\d+/.test(path)) ||
          (host.indexOf('dailymotion.com') !== -1 && path.indexOf('/video/') !== -1) ||
          /\.(mp4|m3u8|webm|mkv|mov)(\?|$)/i.test(href);

        if (routeLooksLikeVideo) {
          hasVideo = true;
          sources.push(href);
        }

        var videos = document.querySelectorAll('video');
        for (var i = 0; i < videos.length; i++) {
          var v = videos[i];
          var vSrc = v.currentSrc || v.src || (v.querySelector('source[src]') ? v.querySelector('source[src]').src : '');
          var isLoadedOrPlaying = (!v.paused && !v.ended) || v.readyState >= 2 || v.videoWidth > 0;
          if (vSrc || isLoadedOrPlaying) {
            hasVideo = true;
            if (vSrc && vSrc.indexOf('http') === 0 && sources.indexOf(vSrc) === -1) {
              sources.push(vSrc);
            }
          }
        }

        if (!hasVideo) {
          var frames = document.querySelectorAll('iframe[src]');
          for (var j = 0; j < frames.length; j++) {
            var fsrc = frames[j].getAttribute('src') || '';
            var lowerF = fsrc.toLowerCase();
            if (lowerF.indexOf('youtube.com/embed/') !== -1 || lowerF.indexOf('player.vimeo.com') !== -1) {
              hasVideo = true;
              if (fsrc.indexOf('http') === 0) sources.push(fsrc);
            }
          }
        }
      }

      var payload = JSON.stringify({
        url: resolvedUrl || href,
        hasVideo: !!hasVideo,
        title: title,
        count: hasVideo ? Math.max(1, sources.length) : 0,
        sources: sources.slice(0, 6)
      });
      if (payload !== lastPayload && window.AndroidVideoDetector && typeof window.AndroidVideoDetector.onVideoState === 'function') {
        lastPayload = payload;
        window.AndroidVideoDetector.onVideoState(payload);
      }
    } catch (e) {}
  };

  var origPush = history.pushState;
  if (origPush) {
    history.pushState = function() {
      origPush.apply(this, arguments);
      setTimeout(window.__vdScanVideos, 180);
    };
  }
  var origReplace = history.replaceState;
  if (origReplace) {
    history.replaceState = function() {
      origReplace.apply(this, arguments);
      setTimeout(window.__vdScanVideos, 180);
    };
  }
  window.addEventListener('popstate', function() { setTimeout(window.__vdScanVideos, 180); });
  ['play', 'playing', 'loadedmetadata', 'loadeddata', 'canplay', 'emptied'].forEach(function(evt) {
    document.addEventListener(evt, function() { window.__vdScanVideos(); }, true);
  });
  try {
    var obs = new MutationObserver(function() { window.__vdScanVideos(); });
    if (document.body) obs.observe(document.body, { childList: true, subtree: true });
  } catch (e) {}
  setInterval(window.__vdScanVideos, 1200);
  window.__vdScanVideos();
})();
"""

/**
 * Resolves the live SPA URL AND checks whether a playable video actually exists or is playing
 * on the current page (YouTube, Shorts, Instagram Reels/Posts, Facebook, TikTok, X, Vimeo, HTML5 <video>).
 */
private const val LIVE_MEDIA_DETECTOR_JS = """
(function() {
  try {
    var href = window.location.href || '';
    var host = (window.location.hostname || '').toLowerCase();
    var path = (window.location.pathname || '').toLowerCase();
    var search = window.location.search || '';
    var title = document.title || '';
    var resolvedUrl = href;
    var hasVideo = false;

    var isYtHost = host === 'youtube.com' || host.endsWith('.youtube.com') || host === 'youtu.be';
    if (isYtHost) {
      var hasSpecificYtRoute =
        (path.indexOf('/watch') === 0 && search.indexOf('v=') !== -1) ||
        path.indexOf('/shorts/') === 0 ||
        path.indexOf('/live/') === 0 ||
        path.indexOf('/playlist') === 0 ||
        (host === 'youtu.be' && path.length > 1);

      if (hasSpecificYtRoute) {
        resolvedUrl = href;
        hasVideo = true;
      } else {
        var player = document.getElementById('movie_player');
        if (player) {
          var pState = typeof player.getPlayerState === 'function' ? player.getPlayerState() : -1;
          var pUrl = typeof player.getVideoUrl === 'function' ? player.getVideoUrl() : '';
          var vData = typeof player.getVideoData === 'function' ? player.getVideoData() : null;
          if (pUrl && (pUrl.indexOf('v=') !== -1 || pUrl.indexOf('/shorts/') !== -1) && pState !== -1 && pState !== 5) {
            resolvedUrl = pUrl;
            hasVideo = true;
          } else if (vData && vData.video_id && pState === 1) {
            resolvedUrl = 'https://www.youtube.com/watch?v=' + vData.video_id;
            hasVideo = true;
          }
        }
        if (!hasVideo) {
          var activeWatch = document.querySelector('ytm-watch[video-id], ytd-watch-flexy[video-id]');
          if (activeWatch) {
            var vid = activeWatch.getAttribute('video-id');
            if (vid) {
              resolvedUrl = 'https://www.youtube.com/watch?v=' + vid;
              hasVideo = true;
            }
          }
        }
      }
    } else {
      // Non-YouTube social & video platforms
      var routeLooksLikeVideo =
        (host.indexOf('instagram.com') !== -1 && (path.indexOf('/reel/') !== -1 || path.indexOf('/reels/') !== -1 || path.indexOf('/p/') !== -1 || path.indexOf('/tv/') !== -1)) ||
        ((host.indexOf('facebook.com') !== -1 || host.indexOf('fb.watch') !== -1) && (path.indexOf('/reel') !== -1 || path.indexOf('/watch') !== -1 || path.indexOf('/videos') !== -1 || path.indexOf('/share/r/') !== -1 || path.indexOf('/share/v/') !== -1 || host.indexOf('fb.watch') !== -1)) ||
        (host.indexOf('tiktok.com') !== -1 && (path.indexOf('/video/') !== -1 || path.indexOf('/t/') !== -1)) ||
        ((host.indexOf('twitter.com') !== -1 || host.indexOf('x.com') !== -1) && path.indexOf('/status/') !== -1) ||
        (host.indexOf('vimeo.com') !== -1 && /\/\d+/.test(path)) ||
        (host.indexOf('dailymotion.com') !== -1 && path.indexOf('/video/') !== -1) ||
        /\.(mp4|m3u8|webm|mkv|mov)(\?|$)/i.test(href);

      if (routeLooksLikeVideo) {
        hasVideo = true;
      }

      // Check active or loaded HTML5 <video> elements anywhere in the DOM
      var videos = document.querySelectorAll('video');
      for (var i = 0; i < videos.length; i++) {
        var v = videos[i];
        var hasSrc = !!(v.currentSrc || v.src || v.querySelector('source[src]'));
        var isLoadedOrPlaying = (!v.paused && !v.ended) || v.readyState >= 2 || v.videoWidth > 0;
        if (hasSrc || isLoadedOrPlaying) {
          hasVideo = true;
          break;
        }
      }

      // Check embedded YouTube/Vimeo video iframes
      if (!hasVideo) {
        var frames = document.querySelectorAll('iframe[src]');
        for (var j = 0; j < frames.length; j++) {
          var fsrc = (frames[j].getAttribute('src') || '').toLowerCase();
          if (fsrc.indexOf('youtube.com/embed/') !== -1 || fsrc.indexOf('player.vimeo.com') !== -1) {
            hasVideo = true;
            break;
          }
        }
      }
    }

    return JSON.stringify({
      url: resolvedUrl || href,
      hasVideo: !!hasVideo,
      title: title
    });
  } catch (e) {
    return JSON.stringify({
      url: window.location.href || '',
      hasVideo: false,
      title: document.title || ''
    });
  }
})();
"""

private data class BrowserTabState(
    val id: String = UUID.randomUUID().toString(),
    val url: String,
    val title: String = "New Tab",
    val isIncognito: Boolean = false
)

private data class BrowserBookmark(
    val url: String,
    val title: String,
    val timestamp: Long = System.currentTimeMillis()
)

private data class BrowserHistoryEntry(
    val url: String,
    val title: String,
    val timestamp: Long = System.currentTimeMillis()
)

private data class DetectedTabVideo(
    val url: String = "",
    val title: String = "",
    val hasVideo: Boolean = false,
    val videoCount: Int = 0,
    val sources: List<String> = emptyList()
)

private enum class BrowserPanelSheet {
    NONE, TABS, BOOKMARKS, HISTORY, SETTINGS, SITE_INFO, DETECTED_MEDIA
}

private object BrowserStorage {
    private fun prefs(context: Context) =
        context.getSharedPreferences(BROWSER_PREFS_NAME, Context.MODE_PRIVATE)

    fun loadBookmarks(context: Context): List<BrowserBookmark> {
        val raw = prefs(context).getString(KEY_BOOKMARKS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val url = obj.optString("url", "")
                    if (url.isNotBlank()) {
                        add(
                            BrowserBookmark(
                                url = url,
                                title = obj.optString("title", url),
                                timestamp = obj.optLong("ts", System.currentTimeMillis())
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveBookmarks(context: Context, list: List<BrowserBookmark>) {
        val arr = JSONArray()
        list.take(200).forEach { b ->
            arr.put(JSONObject().apply {
                put("url", b.url)
                put("title", b.title)
                put("ts", b.timestamp)
            })
        }
        prefs(context).edit().putString(KEY_BOOKMARKS, arr.toString()).apply()
    }

    fun loadHistory(context: Context): List<BrowserHistoryEntry> {
        val raw = prefs(context).getString(KEY_HISTORY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val url = obj.optString("url", "")
                    if (url.isNotBlank()) {
                        add(
                            BrowserHistoryEntry(
                                url = url,
                                title = obj.optString("title", url),
                                timestamp = obj.optLong("ts", System.currentTimeMillis())
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveHistory(context: Context, list: List<BrowserHistoryEntry>) {
        val arr = JSONArray()
        list.take(300).forEach { h ->
            arr.put(JSONObject().apply {
                put("url", h.url)
                put("title", h.title)
                put("ts", h.timestamp)
            })
        }
        prefs(context).edit().putString(KEY_HISTORY, arr.toString()).apply()
    }

    fun getCookiesEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_COOKIES_ENABLED, true)
    fun setCookiesEnabled(context: Context, enabled: Boolean) = prefs(context).edit().putBoolean(KEY_COOKIES_ENABLED, enabled).apply()

    fun getThirdPartyCookies(context: Context): Boolean = prefs(context).getBoolean(KEY_THIRD_PARTY_COOKIES, true)
    fun setThirdPartyCookies(context: Context, enabled: Boolean) = prefs(context).edit().putBoolean(KEY_THIRD_PARTY_COOKIES, enabled).apply()

    fun getJsEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_JS_ENABLED, true)
    fun setJsEnabled(context: Context, enabled: Boolean) = prefs(context).edit().putBoolean(KEY_JS_ENABLED, enabled).apply()

    fun getBlockPopups(context: Context): Boolean = prefs(context).getBoolean(KEY_BLOCK_POPUPS, true)
    fun setBlockPopups(context: Context, enabled: Boolean) = prefs(context).edit().putBoolean(KEY_BLOCK_POPUPS, enabled).apply()

    fun getAdBlockEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_AD_BLOCK_ENABLED, true)
    fun setAdBlockEnabled(context: Context, enabled: Boolean) = prefs(context).edit().putBoolean(KEY_AD_BLOCK_ENABLED, enabled).apply()

    fun getDarkWebMode(context: Context): Boolean = prefs(context).getBoolean(KEY_DARK_WEB_MODE, false)
    fun setDarkWebMode(context: Context, enabled: Boolean) = prefs(context).edit().putBoolean(KEY_DARK_WEB_MODE, enabled).apply()

    fun getSearchEngine(context: Context): BrowserSearchEngine {
        val raw = prefs(context).getString(KEY_SEARCH_ENGINE, BrowserSearchEngine.GOOGLE.name)
        return BrowserSearchEngine.values().firstOrNull { it.name == raw } ?: BrowserSearchEngine.GOOGLE
    }

    fun setSearchEngine(context: Context, engine: BrowserSearchEngine) {
        prefs(context).edit().putString(KEY_SEARCH_ENGINE, engine.name).apply()
    }

    fun getTextZoom(context: Context): Int = prefs(context).getInt(KEY_TEXT_ZOOM, 100).coerceIn(75, 150)
    fun setTextZoom(context: Context, zoom: Int) = prefs(context).edit().putInt(KEY_TEXT_ZOOM, zoom.coerceIn(75, 150)).apply()
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    initialUrl: String,
    onDownloadUrl: (String) -> Unit,
    onCloseBrowser: () -> Unit,
    isMinimized: Boolean = false,
    onMinimizeBrowser: (currentUrl: String, currentTitle: String) -> Unit = { _, _ -> },
    onOpenDownloads: () -> Unit = {},
    onPageMetadataChanged: (url: String, title: String) -> Unit = { _, _ -> }
) {
    val palette = rememberAppAccentPalette()
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    // Multi-tab state (each tab maintains its own live WebView in tabWebViews!)
    val initialTabId = remember { UUID.randomUUID().toString() }
    val normalizedInitialUrl = initialUrl.trim().ifBlank { BROWSER_HOME_URL }
    var tabs by remember {
        mutableStateOf(
            listOf(
                BrowserTabState(
                    id = initialTabId,
                    url = normalizedInitialUrl,
                    title = if (normalizedInitialUrl == BROWSER_HOME_URL) "Home" else normalizedInitialUrl
                )
            )
        )
    }
    var activeTabId by remember { mutableStateOf(initialTabId) }
    val tabWebViews = remember { mutableStateMapOf<String, WebView>() }

    // Per-tab automatic real-time video detection state (shows movable Download button ONLY when a video is detected!)
    val tabDetectedVideos = remember { mutableStateMapOf<String, DetectedTabVideo>() }
    var blockedAdsCount by remember { mutableIntStateOf(0) }

    // Support opening a new URL if initialUrl changes while browser is alive (e.g. link opened from another app!)
    LaunchedEffect(initialUrl) {
        val target = initialUrl.trim()
        val current = tabs.firstOrNull { it.id == activeTabId }
        if (current != null && target.isNotBlank() && target != current.url) {
            tabs = tabs.map { t ->
                if (t.id == activeTabId) t.copy(url = target, title = if (target == BROWSER_HOME_URL) "Home" else target) else t
            }
            tabDetectedVideos[activeTabId] = DetectedTabVideo()
            if (target != BROWSER_HOME_URL) {
                tabWebViews[activeTabId]?.loadUrl(target)
            }
        }
    }

    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
    val activeWebView = tabWebViews[activeTab.id]

    var currentWebUrl by remember { mutableStateOf(activeTab.url) }
    var inputUrlText by remember { mutableStateOf(if (activeTab.url == BROWSER_HOME_URL) "" else activeTab.url) }
    var pageTitle by remember { mutableStateOf(activeTab.title) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var pageProgress by remember { mutableIntStateOf(0) }
    var isLoadingPage by remember { mutableStateOf(activeTab.url != BROWSER_HOME_URL) }
    var isDesktopMode by remember { mutableStateOf(false) }
    var isEditingUrl by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf(BrowserPanelSheet.NONE) }

    // Find in Page state
    var isFindInPageOpen by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var findMatchSummary by remember { mutableStateOf("") }

    // Persisted Chrome-like Bookmarks, History, Ad Blocker, Dark Web Mode, Search Engine & Settings
    var bookmarks by remember { mutableStateOf(BrowserStorage.loadBookmarks(context)) }
    var historyList by remember { mutableStateOf(BrowserStorage.loadHistory(context)) }
    var cookiesEnabled by remember { mutableStateOf(BrowserStorage.getCookiesEnabled(context)) }
    var thirdPartyCookies by remember { mutableStateOf(BrowserStorage.getThirdPartyCookies(context)) }
    var jsEnabled by remember { mutableStateOf(BrowserStorage.getJsEnabled(context)) }
    var blockPopups by remember { mutableStateOf(BrowserStorage.getBlockPopups(context)) }
    var adBlockEnabled by remember { mutableStateOf(BrowserStorage.getAdBlockEnabled(context)) }
    var darkWebMode by remember { mutableStateOf(BrowserStorage.getDarkWebMode(context)) }
    var searchEngine by remember { mutableStateOf(BrowserStorage.getSearchEngine(context)) }
    var textZoomPercent by remember { mutableIntStateOf(BrowserStorage.getTextZoom(context)) }

    // Fullscreen HTML5 video view support (for YouTube / social fullscreen inside WebView)
    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    // Movable Download FAB drag offset & viewport bounds
    var webContainerSize by remember { mutableStateOf(IntSize.Zero) }
    var fabSize by remember { mutableStateOf(IntSize.Zero) }
    var fabOffsetX by remember { mutableFloatStateOf(Float.NaN) }
    var fabOffsetY by remember { mutableFloatStateOf(Float.NaN) }

    val isHomeTab = currentWebUrl == BROWSER_HOME_URL || currentWebUrl.isBlank()
    val activeDetectedVideo = tabDetectedVideos[activeTabId] ?: DetectedTabVideo()

    // Pause WebView playback when minimized so audio stops while keeping exact page & scroll alive!
    LaunchedEffect(isMinimized, activeWebView) {
        if (isMinimized) {
            tabWebViews.values.forEach { wv -> wv.onPause() }
        } else if (!isHomeTab) {
            activeWebView?.onResume()
        }
    }

    // Sync top bar & detection when switching tabs
    LaunchedEffect(activeTabId) {
        val tab = tabs.firstOrNull { it.id == activeTabId } ?: return@LaunchedEffect
        val wv = tabWebViews[tab.id]
        val tabIsHome = tab.url == BROWSER_HOME_URL || tab.url.isBlank()
        val liveUrl = if (tabIsHome) BROWSER_HOME_URL else (wv?.url?.takeIf { it.isNotBlank() && it != "about:blank" } ?: tab.url)
        val liveTitle = if (tabIsHome) (if (tab.isIncognito) "Incognito Home" else "Home") else (wv?.title?.takeIf { it.isNotBlank() } ?: tab.title)
        currentWebUrl = liveUrl
        if (!isEditingUrl) inputUrlText = if (tabIsHome) "" else liveUrl
        pageTitle = liveTitle
        canGoBack = if (tabIsHome) false else (wv?.canGoBack() ?: false)
        canGoForward = if (tabIsHome) false else (wv?.canGoForward() ?: false)
        isLoadingPage = false
        if (tabIsHome) {
            tabDetectedVideos[tab.id] = DetectedTabVideo()
        }
        onPageMetadataChanged(if (tabIsHome) "" else liveUrl, liveTitle)
    }

    // Clean up all tab WebViews ONLY when BrowserScreen is permanently closed/disposed
    DisposableEffect(Unit) {
        onDispose {
            tabWebViews.values.forEach { wv ->
                try {
                    wv.stopLoading()
                    wv.onPause()
                    wv.destroy()
                } catch (_: Exception) {}
            }
            tabWebViews.clear()
        }
    }

    val isBookmarked = remember(bookmarks, currentWebUrl) {
        bookmarks.any { it.url.equals(currentWebUrl, ignoreCase = true) }
    }

    val isSecureHttps = remember(currentWebUrl) {
        currentWebUrl.startsWith("https://", ignoreCase = true)
    }

    val displayHost = remember(currentWebUrl) {
        try {
            Uri.parse(currentWebUrl).host?.removePrefix("www.") ?: currentWebUrl
        } catch (_: Exception) {
            currentWebUrl
        }
    }

    fun recordHistory(url: String, title: String, incognito: Boolean) {
        if (incognito || url.isBlank() || url == "about:blank" || url == BROWSER_HOME_URL) return
        val cleanTitle = title.ifBlank { url }
        val updated = listOf(BrowserHistoryEntry(url = url, title = cleanTitle)) +
                historyList.filterNot { it.url.equals(url, ignoreCase = true) }
        historyList = updated.take(300)
        BrowserStorage.saveHistory(context, historyList)
    }

    fun navigateCurrentTabToUrl(rawTarget: String) {
        val target = if (rawTarget == BROWSER_HOME_URL) BROWSER_HOME_URL else formatWebUrl(rawTarget, searchEngine)
        val tabId = activeTabId
        tabs = tabs.map { t ->
            if (t.id == tabId) {
                t.copy(
                    url = target,
                    title = if (target == BROWSER_HOME_URL) (if (t.isIncognito) "Incognito Home" else "Home") else target
                )
            } else t
        }
        currentWebUrl = target
        inputUrlText = if (target == BROWSER_HOME_URL) "" else target
        isEditingUrl = false
        tabDetectedVideos[tabId] = DetectedTabVideo()
        if (target == BROWSER_HOME_URL) {
            tabWebViews[tabId]?.onPause()
            tabWebViews[tabId]?.stopLoading()
            pageTitle = if (activeTab.isIncognito) "Incognito Home" else "Home"
            isLoadingPage = false
            canGoBack = false
            canGoForward = false
        } else {
            isLoadingPage = true
            tabWebViews[tabId]?.let { wv ->
                wv.onResume()
                wv.loadUrl(target)
            }
        }
    }

    fun goToBrowserHomeTab() {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        navigateCurrentTabToUrl(BROWSER_HOME_URL)
    }

    fun syncFromWebView(tabId: String, view: WebView?, explicitUrl: String? = null, explicitTitle: String? = null) {
        val currentTab = tabs.firstOrNull { it.id == tabId }
        if (currentTab?.url == BROWSER_HOME_URL && explicitUrl == null) return

        val liveUrl = explicitUrl?.takeIf { it.isNotBlank() && it != "about:blank" }
            ?: view?.url?.takeIf { it.isNotBlank() && it != "about:blank" }
        val liveTitle = explicitTitle?.takeIf { it.isNotBlank() }
            ?: view?.title?.takeIf { it.isNotBlank() }

        tabs = tabs.map { tab ->
            if (tab.id == tabId) {
                tab.copy(
                    url = liveUrl ?: tab.url,
                    title = liveTitle ?: tab.title
                )
            } else tab
        }

        if (tabId == activeTabId) {
            if (liveUrl != null && liveUrl != currentWebUrl) {
                currentWebUrl = liveUrl
                if (!isEditingUrl) inputUrlText = liveUrl
            }
            if (liveTitle != null) {
                pageTitle = liveTitle
            }
            if (view != null) {
                canGoBack = view.canGoBack()
                canGoForward = view.canGoForward()
            }
            onPageMetadataChanged(currentWebUrl, pageTitle)
        }
    }

    fun detectLiveMedia(onResult: (resolvedUrl: String, hasVideo: Boolean, resolvedTitle: String) -> Unit) {
        if (isHomeTab) {
            tabDetectedVideos[activeTabId] = DetectedTabVideo()
            onResult("", false, pageTitle)
            return
        }
        val wv = tabWebViews[activeTabId]
        if (wv == null) {
            onResult(currentWebUrl, false, pageTitle)
            return
        }
        wv.evaluateJavascript(LIVE_MEDIA_DETECTOR_JS) { raw ->
            val jsonStr = parseJsStringResult(raw)
            var resolvedUrl = wv.url?.takeIf { it.isNotBlank() && it != "about:blank" } ?: currentWebUrl
            var hasVideo = false
            var resolvedTitle = wv.title?.takeIf { it.isNotBlank() } ?: pageTitle

            if (!jsonStr.isNullOrBlank()) {
                try {
                    val obj = JSONObject(jsonStr)
                    val jsUrl = obj.optString("url", "")
                    if (jsUrl.startsWith("http://") || jsUrl.startsWith("https://")) {
                        resolvedUrl = jsUrl
                    }
                    hasVideo = obj.optBoolean("hasVideo", false)
                    val jsTitle = obj.optString("title", "")
                    if (jsTitle.isNotBlank()) resolvedTitle = jsTitle
                } catch (_: Exception) {
                    if (jsonStr.startsWith("http://") || jsonStr.startsWith("https://")) {
                        resolvedUrl = jsonStr
                    }
                }
            }
            val existing = tabDetectedVideos[activeTabId]
            val mergedSources = buildList {
                if (hasVideo && resolvedUrl.startsWith("http")) add(resolvedUrl)
                existing?.sources?.forEach { s -> if (s !in this) add(s) }
            }.take(6)
            tabDetectedVideos[activeTabId] = DetectedTabVideo(
                url = if (hasVideo) resolvedUrl else "",
                title = resolvedTitle,
                hasVideo = hasVideo,
                videoCount = if (hasVideo) maxOf(1, mergedSources.size) else 0,
                sources = if (hasVideo) mergedSources else emptyList()
            )
            syncFromWebView(activeTabId, wv, resolvedUrl, resolvedTitle)
            onResult(resolvedUrl, hasVideo, resolvedTitle)
        }
    }

    // Continuous lightweight auto-video detector for the active tab (shows Download FAB when video exists, hides when none!)
    LaunchedEffect(activeTabId, isHomeTab, isMinimized) {
        if (isHomeTab || isMinimized) return@LaunchedEffect
        while (true) {
            delay(1350L)
            if (!isHomeTab && !isMinimized) {
                detectLiveMedia { _, _, _ -> }
            }
        }
    }

    fun triggerDownloadCurrentVideo(explicitTargetUrl: String? = null) {
        if (!explicitTargetUrl.isNullOrBlank()) {
            tabWebViews[activeTabId]?.onPause()
            onMinimizeBrowser(explicitTargetUrl, pageTitle)
            onDownloadUrl(explicitTargetUrl)
            return
        }
        detectLiveMedia { resolvedUrl, hasVideo, resolvedTitle ->
            if (!hasVideo) {
                Toast.makeText(
                    context,
                    "No playable video detected on this page.",
                    Toast.LENGTH_SHORT
                ).show()
                return@detectLiveMedia
            }
            tabWebViews[activeTabId]?.onPause()
            onMinimizeBrowser(resolvedUrl, resolvedTitle)
            onDownloadUrl(resolvedUrl)
        }
    }

    fun toggleBookmarkCurrentPage() {
        if (isHomeTab) {
            activeSheet = BrowserPanelSheet.BOOKMARKS
            return
        }
        val targetUrl = tabWebViews[activeTabId]?.url?.takeIf { it.isNotBlank() } ?: currentWebUrl
        val targetTitle = pageTitle.ifBlank { displayHost }
        if (bookmarks.any { it.url.equals(targetUrl, ignoreCase = true) }) {
            bookmarks = bookmarks.filterNot { it.url.equals(targetUrl, ignoreCase = true) }
            Toast.makeText(context, "Bookmark removed", Toast.LENGTH_SHORT).show()
        } else {
            bookmarks = listOf(BrowserBookmark(url = targetUrl, title = targetTitle)) + bookmarks
            Toast.makeText(context, "Bookmarked!", Toast.LENGTH_SHORT).show()
        }
        BrowserStorage.saveBookmarks(context, bookmarks)
    }

    fun openNewTab(url: String = BROWSER_HOME_URL, incognito: Boolean = false) {
        val newTab = BrowserTabState(
            url = url,
            title = if (url == BROWSER_HOME_URL) (if (incognito) "Incognito Home" else "Home") else url,
            isIncognito = incognito
        )
        tabs = tabs + newTab
        activeTabId = newTab.id
        activeSheet = BrowserPanelSheet.NONE
    }

    fun closeTab(tabId: String) {
        tabDetectedVideos.remove(tabId)
        tabWebViews.remove(tabId)?.let { wv ->
            try {
                wv.stopLoading()
                wv.onPause()
                wv.destroy()
            } catch (_: Exception) {}
        }
        val remaining = tabs.filterNot { it.id == tabId }
        if (remaining.isEmpty()) {
            onCloseBrowser()
        } else {
            tabs = remaining
            if (activeTabId == tabId) {
                activeTabId = remaining.last().id
            }
        }
    }

    fun navigateToInput(rawOverride: String? = null) {
        keyboardController?.hide()
        focusManager.clearFocus()
        isEditingUrl = false
        val query = (rawOverride ?: inputUrlText).trim()
        if (query.isBlank()) return
        navigateCurrentTabToUrl(query)
    }

    fun applyDarkWebModeToView(wv: WebView?, enabled: Boolean) {
        wv?.evaluateJavascript(if (enabled) FORCE_DARK_WEB_JS else REMOVE_DARK_WEB_JS, null)
    }

    fun applySettingsToAllWebViews() {
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(cookiesEnabled)
        tabWebViews.forEach { (id, wv) ->
            val isIncog = tabs.firstOrNull { it.id == id }?.isIncognito == true
            wv.settings.javaScriptEnabled = jsEnabled
            wv.settings.textZoom = textZoomPercent
            wv.settings.userAgentString = if (isDesktopMode) DESKTOP_USER_AGENT else MOBILE_USER_AGENT
            wv.settings.useWideViewPort = true
            wv.settings.loadWithOverviewMode = isDesktopMode
            cookieManager.setAcceptThirdPartyCookies(wv, cookiesEnabled && thirdPartyCookies && !isIncog)
            applyDarkWebModeToView(wv, darkWebMode)
        }
        cookieManager.flush()
    }

    fun toggleDesktopSite() {
        val nextMode = !isDesktopMode
        isDesktopMode = nextMode
        tabWebViews[activeTabId]?.let { wv ->
            wv.settings.userAgentString = if (nextMode) DESKTOP_USER_AGENT else MOBILE_USER_AGENT
            wv.settings.useWideViewPort = true
            wv.settings.loadWithOverviewMode = nextMode
            if (!isHomeTab) wv.reload()
        }
        Toast.makeText(
            context,
            if (nextMode) "Desktop site enabled" else "Mobile site enabled",
            Toast.LENGTH_SHORT
        ).show()
    }

    BackHandler(enabled = !isMinimized && (customFullscreenView != null || activeSheet != BrowserPanelSheet.NONE || isFindInPageOpen || isEditingUrl || canGoBack)) {
        when {
            customFullscreenView != null -> {
                customViewCallback?.onCustomViewHidden()
                customFullscreenView = null
                customViewCallback = null
            }
            activeSheet != BrowserPanelSheet.NONE -> activeSheet = BrowserPanelSheet.NONE
            isFindInPageOpen -> {
                isFindInPageOpen = false
                findQuery = ""
                findMatchSummary = ""
                tabWebViews[activeTabId]?.clearMatches()
            }
            isEditingUrl -> {
                isEditingUrl = false
                inputUrlText = currentWebUrl
                focusManager.clearFocus()
            }
            canGoBack -> tabWebViews[activeTabId]?.goBack()
        }
    }

    // When minimized, keep composable mounted at 0.dp so all live WebView tabs stay 100% preserved in memory!
    val rootModifier = if (isMinimized) {
        Modifier
            .size(0.dp)
            .alpha(0f)
    } else {
        Modifier
            .fillMaxSize()
            .background(palette.canvas)
    }

    Box(modifier = rootModifier) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── Chrome-Class Top Bar: Minimize, Smart Address Bar, Tab Counter, Overflow ──
            Surface(
                color = if (activeTab.isIncognito) Color(0xFF1F2937) else palette.surface,
                tonalElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Minimize Browser Button (keeps session alive as floating bubble!)
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = palette.surfaceSubtle,
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onMinimizeBrowser(currentWebUrl, pageTitle)
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                BrowserMinimizeGlyph(color = palette.textPrimary)
                            }
                        }

                        // Smart Chrome Address Field
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isEditingUrl) palette.surface else palette.surfaceSubtle,
                            border = BorderStroke(
                                width = if (isEditingUrl) 1.5.dp else 1.dp,
                                color = if (isEditingUrl) palette.accent else palette.border
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = !isEditingUrl) {
                                    if (!isHomeTab) {
                                        syncFromWebView(activeTabId, tabWebViews[activeTabId])
                                        inputUrlText = tabWebViews[activeTabId]?.url?.takeIf { it.isNotBlank() } ?: currentWebUrl
                                    } else {
                                        inputUrlText = ""
                                    }
                                    isEditingUrl = true
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = !isHomeTab && !isEditingUrl) {
                                            activeSheet = BrowserPanelSheet.SITE_INFO
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    BrowserLockGlyph(
                                        isSecure = isSecureHttps || isHomeTab,
                                        color = when {
                                            isHomeTab -> palette.accent
                                            isSecureHttps -> palette.success
                                            else -> palette.textMuted
                                        }
                                    )
                                }
                                Spacer(modifier = Modifier.width(5.dp))

                                if (isEditingUrl) {
                                    BasicTextField(
                                        value = inputUrlText,
                                        onValueChange = { inputUrlText = it },
                                        singleLine = true,
                                        textStyle = TextStyle(
                                            color = palette.textPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        cursorBrush = SolidColor(palette.accent),
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Uri,
                                            imeAction = ImeAction.Go
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onGo = { navigateToInput() }
                                        ),
                                        modifier = Modifier.weight(1f),
                                        decorationBox = { innerTextField ->
                                            Box(contentAlignment = Alignment.CenterStart) {
                                                if (inputUrlText.isBlank()) {
                                                    Text(
                                                        text = "Search ${searchEngine.displayName} or type URL",
                                                        fontSize = 13.sp,
                                                        color = palette.textMuted
                                                    )
                                                }
                                                innerTextField()
                                            }
                                        }
                                    )
                                    if (inputUrlText.isNotEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .clickable { inputUrlText = "" },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            BrowserCloseGlyph(color = palette.textMuted, sizeDp = 12)
                                        }
                                    }
                                } else {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = when {
                                                isHomeTab && activeTab.isIncognito -> "Incognito · Home"
                                                isHomeTab -> "Search ${searchEngine.displayName} or enter URL"
                                                else -> (if (activeTab.isIncognito) "Incognito · " else "") + displayHost.ifBlank { pageTitle }
                                            },
                                            fontSize = 12.5.sp,
                                            fontWeight = if (isHomeTab) FontWeight.Medium else FontWeight.SemiBold,
                                            color = if (isHomeTab) palette.textMuted else palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!isHomeTab && pageTitle.isNotBlank() && !pageTitle.equals(displayHost, ignoreCase = true)) {
                                            Text(
                                                text = pageTitle,
                                                fontSize = 10.sp,
                                                color = palette.textMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                lineHeight = 12.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Chrome-style Tab Switcher Counter Button [N]
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = palette.surfaceSubtle,
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    activeSheet = BrowserPanelSheet.TABS
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .border(1.6.dp, palette.textPrimary, RoundedCornerShape(5.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (tabs.size > 99) ":D" else "${tabs.size}",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = palette.textPrimary
                                    )
                                }
                            }
                        }

                        // Chrome Overflow Menu (New Tab, Incognito, Bookmarks, History, Downloads, Find, Cookies/Settings, Close)
                        Box {
                            Surface(
                                shape = RoundedCornerShape(11.dp),
                                color = palette.surfaceSubtle,
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .clickable { showOverflowMenu = true }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    BrowserMoreGlyph(color = palette.textPrimary)
                                }
                            }

                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false },
                                modifier = Modifier
                                    .widthIn(min = 215.dp)
                                    .background(palette.surface)
                            ) {
                                // Chrome Quick Icon Row inside Menu (Forward, Bookmark Star, Reload, Share)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    IconButton(
                                        onClick = {
                                            showOverflowMenu = false
                                            toggleBookmarkCurrentPage()
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        BrowserStarGlyph(
                                            filled = isBookmarked,
                                            color = if (isBookmarked) palette.accent else palette.textPrimary
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            showOverflowMenu = false
                                            if (isLoadingPage) tabWebViews[activeTabId]?.stopLoading()
                                            else tabWebViews[activeTabId]?.reload()
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        BrowserRefreshGlyph(color = palette.textPrimary)
                                    }
                                    IconButton(
                                        onClick = {
                                            showOverflowMenu = false
                                            detectLiveMedia { liveUrl, _, _ ->
                                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, liveUrl)
                                                    putExtra(Intent.EXTRA_SUBJECT, pageTitle)
                                                }
                                                context.startActivity(Intent.createChooser(shareIntent, "Share link"))
                                            }
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        BrowserShareGlyph(color = palette.textPrimary)
                                    }
                                    IconButton(
                                        onClick = {
                                            showOverflowMenu = false
                                            onMinimizeBrowser(currentWebUrl, pageTitle)
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        BrowserMinimizeGlyph(color = palette.accent)
                                    }
                                }

                                HorizontalDivider(thickness = 1.dp, color = palette.divider)

                                DropdownMenuItem(
                                    text = { Text("New tab", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium) },
                                    onClick = { showOverflowMenu = false; openNewTab(BROWSER_HOME_URL, incognito = false) }
                                )
                                DropdownMenuItem(
                                    text = { Text("New Incognito tab", color = palette.textPrimary, fontSize = 13.sp) },
                                    onClick = { showOverflowMenu = false; openNewTab(BROWSER_HOME_URL, incognito = true) }
                                )
                                if (activeDetectedVideo.hasVideo && !isHomeTab) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "Detected videos (${activeDetectedVideo.videoCount})",
                                                color = palette.success,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        },
                                        onClick = { showOverflowMenu = false; activeSheet = BrowserPanelSheet.DETECTED_MEDIA }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("History (${historyList.size})", color = palette.textPrimary, fontSize = 13.sp) },
                                    onClick = { showOverflowMenu = false; activeSheet = BrowserPanelSheet.HISTORY }
                                )
                                DropdownMenuItem(
                                    text = { Text("Bookmarks (${bookmarks.size})", color = palette.textPrimary, fontSize = 13.sp) },
                                    onClick = { showOverflowMenu = false; activeSheet = BrowserPanelSheet.BOOKMARKS }
                                )
                                DropdownMenuItem(
                                    text = { Text("Downloads", color = palette.accentText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onMinimizeBrowser(currentWebUrl, pageTitle)
                                        onOpenDownloads()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Find in page", color = palette.textPrimary, fontSize = 13.sp) },
                                    onClick = { showOverflowMenu = false; isFindInPageOpen = true }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (isDesktopMode) "Mobile site" else "Desktop site",
                                            color = palette.textPrimary,
                                            fontSize = 13.sp
                                        )
                                    },
                                    onClick = { showOverflowMenu = false; toggleDesktopSite() }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (darkWebMode) "Disable Dark Web Mode" else "Force Dark Web Mode",
                                            color = palette.textPrimary,
                                            fontSize = 13.sp
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        darkWebMode = !darkWebMode
                                        BrowserStorage.setDarkWebMode(context, darkWebMode)
                                        applySettingsToAllWebViews()
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Ad Blocker: ${if (adBlockEnabled) "ON ($blockedAdsCount)" else "OFF"}",
                                            color = if (adBlockEnabled) palette.success else palette.textSecondary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        adBlockEnabled = !adBlockEnabled
                                        BrowserStorage.setAdBlockEnabled(context, adBlockEnabled)
                                        Toast.makeText(
                                            context,
                                            if (adBlockEnabled) "Ad & Tracker Blocker enabled" else "Ad Blocker paused",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Copy link", color = palette.textPrimary, fontSize = 13.sp) },
                                    onClick = {
                                        showOverflowMenu = false
                                        detectLiveMedia { liveUrl, _, _ ->
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("URL", liveUrl.ifBlank { currentWebUrl }))
                                            Toast.makeText(context, "URL copied", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Cookies & browser settings", color = palette.textPrimary, fontSize = 13.sp) },
                                    onClick = { showOverflowMenu = false; activeSheet = BrowserPanelSheet.SETTINGS }
                                )
                                HorizontalDivider(thickness = 1.dp, color = palette.divider)
                                DropdownMenuItem(
                                    text = { Text("Exit browser", color = palette.danger, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) },
                                    onClick = { showOverflowMenu = false; onCloseBrowser() }
                                )
                            }
                        }
                    }

                    // Inline Chrome "Find in Page" Bar
                    AnimatedVisibility(visible = isFindInPageOpen) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = palette.surfaceSubtle,
                                border = BorderStroke(1.dp, palette.accentBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    BasicTextField(
                                        value = findQuery,
                                        onValueChange = { q ->
                                            findQuery = q
                                            tabWebViews[activeTabId]?.let { wv ->
                                                if (q.isBlank()) {
                                                    wv.clearMatches()
                                                    findMatchSummary = ""
                                                } else {
                                                    wv.findAllAsync(q)
                                                }
                                            }
                                        },
                                        singleLine = true,
                                        textStyle = TextStyle(color = palette.textPrimary, fontSize = 12.5.sp),
                                        cursorBrush = SolidColor(palette.accent),
                                        modifier = Modifier.weight(1f),
                                        decorationBox = { inner ->
                                            if (findQuery.isBlank()) {
                                                Text("Find in page...", fontSize = 12.5.sp, color = palette.textMuted)
                                            }
                                            inner()
                                        }
                                    )
                                    if (findMatchSummary.isNotBlank()) {
                                        Text(findMatchSummary, fontSize = 11.sp, color = palette.textMuted)
                                    }
                                }
                            }
                            TextButton(
                                onClick = { tabWebViews[activeTabId]?.findNext(false) },
                                contentPadding = PaddingValues(horizontal = 6.dp)
                            ) { Text("Prev", fontSize = 12.sp, color = palette.accentText) }
                            TextButton(
                                onClick = { tabWebViews[activeTabId]?.findNext(true) },
                                contentPadding = PaddingValues(horizontal = 6.dp)
                            ) { Text("Next", fontSize = 12.sp, color = palette.accentText) }
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        isFindInPageOpen = false
                                        findQuery = ""
                                        findMatchSummary = ""
                                        tabWebViews[activeTabId]?.clearMatches()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                BrowserCloseGlyph(color = palette.textSecondary, sizeDp = 13)
                            }
                        }
                    }

                    // Dynamic Theme Progress Bar
                    if (isLoadingPage && pageProgress < 100) {
                        LinearProgressIndicator(
                            progress = { (pageProgress / 100f).coerceIn(0.05f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.5.dp),
                            color = palette.accent,
                            trackColor = palette.accentContainer
                        )
                    } else {
                        HorizontalDivider(thickness = 1.dp, color = palette.divider)
                    }
                }
            }

            // ── Embedded Multi-Tab WebView Host + Browser Home Start Page + Omnibox Suggestions + Auto-Detected Download FAB ──
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onSizeChanged { newSize ->
                        webContainerSize = newSize
                        if (fabOffsetX.isNaN() && newSize.width > 0 && newSize.height > 0) {
                            val padPx = with(density) { 16.dp.toPx() }
                            val estW = with(density) { 142.dp.toPx() }
                            val estH = with(density) { 46.dp.toPx() }
                            fabOffsetX = (newSize.width - estW - padPx).coerceAtLeast(padPx)
                            fabOffsetY = (newSize.height - estH - padPx).coerceAtLeast(padPx)
                        }
                    }
            ) {
                // Render active tab WebView via persistent FrameLayout host so switching tabs never reloads!
                if (!isHomeTab) {
                    AndroidView(
                        factory = { ctx ->
                            FrameLayout(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            }
                        },
                        update = { container ->
                            val tab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
                            val wv = tabWebViews.getOrPut(tab.id) {
                                createConfiguredWebView(
                                    context = container.context,
                                    tab = tab,
                                    isDesktopMode = isDesktopMode,
                                    cookiesEnabled = cookiesEnabled,
                                    thirdPartyCookies = thirdPartyCookies,
                                    jsEnabled = jsEnabled,
                                    blockPopups = blockPopups,
                                    adBlockEnabledProvider = { adBlockEnabled },
                                    darkWebModeProvider = { darkWebMode },
                                    textZoomPercent = textZoomPercent,
                                    onSync = { view, url, title -> syncFromWebView(tab.id, view, url, title) },
                                    onLoadingChanged = { loading ->
                                        if (tab.id == activeTabId) isLoadingPage = loading
                                    },
                                    onProgressChanged = { progress ->
                                        if (tab.id == activeTabId) pageProgress = progress
                                    },
                                    onRecordHistory = { url, title -> recordHistory(url, title, tab.isIncognito) },
                                    onFindResults = { activeIdx, count ->
                                        if (tab.id == activeTabId) {
                                            findMatchSummary = if (count > 0) "${activeIdx + 1}/$count" else "0/0"
                                        }
                                    },
                                    onAdBlocked = { blockedAdsCount += 1 },
                                    onVideoDetected = { detected ->
                                        tabDetectedVideos[tab.id] = detected
                                    },
                                    onSniffedMediaUrl = { mediaUrl ->
                                        val prev = tabDetectedVideos[tab.id] ?: DetectedTabVideo()
                                        if (mediaUrl !in prev.sources) {
                                            val updatedSources = (prev.sources + mediaUrl).take(6)
                                            tabDetectedVideos[tab.id] = prev.copy(
                                                url = prev.url.ifBlank { currentWebUrl },
                                                title = prev.title.ifBlank { pageTitle },
                                                hasVideo = true,
                                                videoCount = maxOf(1, updatedSources.size),
                                                sources = updatedSources
                                            )
                                        }
                                    },
                                    onShowCustomView = { view, cb ->
                                        customFullscreenView = view
                                        customViewCallback = cb
                                    },
                                    onHideCustomView = {
                                        customFullscreenView = null
                                        customViewCallback = null
                                    }
                                )
                            }

                            if (container.childCount != 1 || container.getChildAt(0) !== wv) {
                                container.removeAllViews()
                                (wv.parent as? ViewGroup)?.removeView(wv)
                                container.addView(
                                    wv,
                                    FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    // Rich Chrome-Class Browser Home / Speed Dial Start Page
                    BrowserHomeStartPage(
                        isIncognito = activeTab.isIncognito,
                        searchEngine = searchEngine,
                        blockedAdsCount = blockedAdsCount,
                        bookmarks = bookmarks,
                        recentHistory = historyList,
                        palette = palette,
                        onSelectEngine = { eng ->
                            searchEngine = eng
                            BrowserStorage.setSearchEngine(context, eng)
                        },
                        onOpenUrl = { url -> navigateCurrentTabToUrl(url) },
                        onFocusSearch = {
                            inputUrlText = ""
                            isEditingUrl = true
                        },
                        onOpenBookmarks = { activeSheet = BrowserPanelSheet.BOOKMARKS },
                        onOpenHistory = { activeSheet = BrowserPanelSheet.HISTORY }
                    )
                }

                // Live Chrome Omnibox Suggestions + "Paste & Go" Overlay when typing in the address bar
                if (isEditingUrl) {
                    BrowserOmniboxSuggestionsOverlay(
                        query = inputUrlText,
                        searchEngine = searchEngine,
                        bookmarks = bookmarks,
                        history = historyList,
                        palette = palette,
                        onSelectUrl = { selected -> navigateToInput(selected) },
                        onDismiss = {
                            isEditingUrl = false
                            inputUrlText = if (isHomeTab) "" else currentWebUrl
                            focusManager.clearFocus()
                        }
                    )
                }

                // Auto-Video-Detect Movable Floating Download Button:
                // AUTOMATICALLY APPEARS ONLY when a real video is detected on the active page; HIDES when no video exists!
                androidx.compose.animation.AnimatedVisibility(
                    visible = activeDetectedVideo.hasVideo && !isHomeTab && !isEditingUrl && customFullscreenView == null,
                    enter = scaleIn(initialScale = 0.82f) + fadeIn(),
                    exit = scaleOut(targetScale = 0.82f) + fadeOut()
                ) {
                    val padPx = with(density) { 10.dp.toPx() }
                    val maxX = (webContainerSize.width - fabSize.width - padPx).coerceAtLeast(padPx)
                    val maxY = (webContainerSize.height - fabSize.height - padPx).coerceAtLeast(padPx)
                    val clampedX = if (fabOffsetX.isNaN()) maxX else fabOffsetX.coerceIn(padPx, maxX)
                    val clampedY = if (fabOffsetY.isNaN()) maxY else fabOffsetY.coerceIn(padPx, maxY)

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(clampedX.roundToInt(), clampedY.roundToInt()) }
                            .onSizeChanged { fabSize = it }
                            .pointerInput(webContainerSize) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val curX = if (fabOffsetX.isNaN()) clampedX else fabOffsetX
                                    val curY = if (fabOffsetY.isNaN()) clampedY else fabOffsetY
                                    fabOffsetX = (curX + dragAmount.x).coerceIn(padPx, maxX)
                                    fabOffsetY = (curY + dragAmount.y).coerceIn(padPx, maxY)
                                }
                            }
                            .shadow(12.dp, RoundedCornerShape(18.dp), ambientColor = palette.accent, spotColor = palette.accent)
                            .clip(RoundedCornerShape(18.dp))
                            .background(palette.gradientBrush)
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                triggerDownloadCurrentVideo()
                            }
                            .padding(horizontal = 14.dp, vertical = 11.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF4ADE80))
                            )
                            BrowserDownloadGlyph(color = palette.onAccent)
                            Text(
                                text = if (activeDetectedVideo.videoCount > 1) {
                                    "Download (${activeDetectedVideo.videoCount})"
                                } else {
                                    "Download"
                                },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.onAccent
                            )
                        }
                    }
                }
            }

            // ── Professional Bottom Browser Navigation Bar: Back, Forward, Home (Browser Home Tab), Bookmark, Exit ──
            Surface(
                color = if (activeTab.isIncognito) Color(0xFF1F2937) else palette.surface,
                tonalElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.navigationBarsPadding()) {
                    HorizontalDivider(thickness = 1.dp, color = palette.divider)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BrowserLabeledNavButton(
                            label = "Back",
                            enabled = canGoBack,
                            labelColor = if (canGoBack) palette.textSecondary else palette.textMuted.copy(alpha = 0.35f),
                            onClick = { tabWebViews[activeTabId]?.goBack() }
                        ) {
                            BrowserChevronGlyph(
                                pointsLeft = true,
                                color = if (canGoBack) palette.textPrimary else palette.textMuted.copy(alpha = 0.35f)
                            )
                        }

                        BrowserLabeledNavButton(
                            label = "Forward",
                            enabled = canGoForward,
                            labelColor = if (canGoForward) palette.textSecondary else palette.textMuted.copy(alpha = 0.35f),
                            onClick = { tabWebViews[activeTabId]?.goForward() }
                        ) {
                            BrowserChevronGlyph(
                                pointsLeft = false,
                                color = if (canGoForward) palette.textPrimary else palette.textMuted.copy(alpha = 0.35f)
                            )
                        }

                        // Browser Home Button -> Opens the Browser Home / Speed Dial Tab!
                        BrowserLabeledNavButton(
                            label = "Home",
                            enabled = true,
                            labelColor = if (isHomeTab) palette.accent else palette.textSecondary,
                            onClick = { goToBrowserHomeTab() }
                        ) {
                            BrowserHomeGlyph(
                                color = if (isHomeTab) palette.accent else palette.textPrimary
                            )
                        }

                        BrowserLabeledNavButton(
                            label = if (isHomeTab) "Saved" else "Bookmark",
                            enabled = true,
                            labelColor = if (isBookmarked && !isHomeTab) palette.accent else palette.textSecondary,
                            onClick = { toggleBookmarkCurrentPage() }
                        ) {
                            BrowserStarGlyph(
                                filled = isBookmarked && !isHomeTab,
                                color = if (isBookmarked && !isHomeTab) palette.accent else palette.textPrimary
                            )
                        }

                        // Exit Button (Replaces old Home-exit icon with unmistakable Exit icon & label!)
                        BrowserLabeledNavButton(
                            label = "Exit",
                            enabled = true,
                            labelColor = palette.danger,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onCloseBrowser()
                            }
                        ) {
                            BrowserExitGlyph(color = palette.danger)
                        }
                    }
                }
            }
        }

        // ── HTML5 Fullscreen Video Overlay (when user taps YouTube fullscreen inside browser) ──
        if (customFullscreenView != null && !isMinimized) {
            AndroidView(
                factory = { customFullscreenView!! },
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .zIndex(50f)
            )
        }

        // ── Chrome-Style Modal Sheets (Tabs, Bookmarks, History, Cookies & Settings) ──
        if (activeSheet != BrowserPanelSheet.NONE && !isMinimized) {
            ModalBottomSheet(
                onDismissRequest = { activeSheet = BrowserPanelSheet.NONE },
                containerColor = palette.surface,
                contentColor = palette.textPrimary
            ) {
                when (activeSheet) {
                    BrowserPanelSheet.TABS -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Tabs (${tabs.size})", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { openNewTab("https://www.google.com", incognito = true) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text("+ Incognito", fontSize = 12.sp)
                                    }
                                    Button(
                                        onClick = { openNewTab("https://www.google.com", incognito = false) },
                                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                    ) {
                                        Text("+ New Tab", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.heightIn(max = 360.dp)
                            ) {
                                items(tabs, key = { it.id }) { tab ->
                                    val isCurrent = tab.id == activeTabId
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (isCurrent) palette.accentContainer else palette.surfaceSubtle,
                                        border = BorderStroke(1.dp, if (isCurrent) palette.accent else palette.border),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                activeTabId = tab.id
                                                activeSheet = BrowserPanelSheet.NONE
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = (if (tab.isIncognito) "[Incognito] " else "") + tab.title.ifBlank { tab.url },
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isCurrent) palette.onAccentContainer else palette.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = tab.url,
                                                    fontSize = 11.sp,
                                                    color = palette.textMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(CircleShape)
                                                    .clickable { closeTab(tab.id) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                BrowserCloseGlyph(color = palette.textSecondary, sizeDp = 13)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    BrowserPanelSheet.BOOKMARKS -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Bookmarks (${bookmarks.size})", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                                TextButton(onClick = { toggleBookmarkCurrentPage() }) {
                                    Text(
                                        text = if (isBookmarked) "Remove current" else "+ Bookmark page",
                                        color = palette.accentText,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            if (bookmarks.isEmpty()) {
                                Text(
                                    text = "No bookmarks saved yet. Tap the star icon on any page to bookmark it.",
                                    fontSize = 13.sp,
                                    color = palette.textMuted,
                                    modifier = Modifier.padding(vertical = 20.dp)
                                )
                            } else {
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.heightIn(max = 360.dp)
                                ) {
                                    items(bookmarks, key = { it.url }) { bm ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = palette.surfaceSubtle,
                                            border = BorderStroke(1.dp, palette.border),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    navigateCurrentTabToUrl(bm.url)
                                                    activeSheet = BrowserPanelSheet.NONE
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(bm.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(bm.url, fontSize = 11.sp, color = palette.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .size(30.dp)
                                                        .clip(CircleShape)
                                                        .clickable {
                                                            bookmarks = bookmarks.filterNot { it.url == bm.url }
                                                            BrowserStorage.saveBookmarks(context, bookmarks)
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    BrowserCloseGlyph(color = palette.textMuted, sizeDp = 12)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    BrowserPanelSheet.HISTORY -> {
                        var historySearch by remember { mutableStateOf("") }
                        val filteredHistory = remember(historyList, historySearch) {
                            if (historySearch.isBlank()) historyList
                            else historyList.filter {
                                it.title.contains(historySearch, ignoreCase = true) ||
                                        it.url.contains(historySearch, ignoreCase = true)
                            }
                        }
                        val timeFormatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Browsing History", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                                if (historyList.isNotEmpty()) {
                                    TextButton(onClick = {
                                        historyList = emptyList()
                                        BrowserStorage.saveHistory(context, emptyList())
                                        Toast.makeText(context, "Browsing history cleared", Toast.LENGTH_SHORT).show()
                                    }) {
                                        Text("Clear all", color = palette.danger, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = historySearch,
                                onValueChange = { historySearch = it },
                                placeholder = { Text("Search history...", fontSize = 13.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (filteredHistory.isEmpty()) {
                                Text(
                                    text = "No browsing history yet.",
                                    fontSize = 13.sp,
                                    color = palette.textMuted,
                                    modifier = Modifier.padding(vertical = 20.dp)
                                )
                            } else {
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.heightIn(max = 340.dp)
                                ) {
                                    items(filteredHistory, key = { "${it.url}_${it.timestamp}" }) { entry ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = palette.surfaceSubtle,
                                            border = BorderStroke(1.dp, palette.border),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    navigateCurrentTabToUrl(entry.url)
                                                    activeSheet = BrowserPanelSheet.NONE
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(entry.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(
                                                        text = "${timeFormatter.format(Date(entry.timestamp))} · ${entry.url}",
                                                        fontSize = 11.sp,
                                                        color = palette.textMuted,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(CircleShape)
                                                        .clickable {
                                                            historyList = historyList.filterNot { it.url == entry.url && it.timestamp == entry.timestamp }
                                                            BrowserStorage.saveHistory(context, historyList)
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    BrowserCloseGlyph(color = palette.textMuted, sizeDp = 12)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    BrowserPanelSheet.SETTINGS -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 26.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Browser Settings & Cookies", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)

                            BrowserSettingSwitchRow(
                                title = "Allow cookies",
                                subtitle = "Stay signed in on YouTube, Instagram & sites",
                                checked = cookiesEnabled,
                                palette = palette,
                                onCheckedChange = {
                                    cookiesEnabled = it
                                    BrowserStorage.setCookiesEnabled(context, it)
                                    applySettingsToAllWebViews()
                                }
                            )

                            BrowserSettingSwitchRow(
                                title = "Third-party cookies",
                                subtitle = "Required by some embedded video players",
                                checked = thirdPartyCookies,
                                palette = palette,
                                onCheckedChange = {
                                    thirdPartyCookies = it
                                    BrowserStorage.setThirdPartyCookies(context, it)
                                    applySettingsToAllWebViews()
                                }
                            )

                            BrowserSettingSwitchRow(
                                title = "JavaScript",
                                subtitle = "Required for YouTube, Reels & modern pages",
                                checked = jsEnabled,
                                palette = palette,
                                onCheckedChange = {
                                    jsEnabled = it
                                    BrowserStorage.setJsEnabled(context, it)
                                    applySettingsToAllWebViews()
                                    tabWebViews[activeTabId]?.reload()
                                }
                            )

                            BrowserSettingSwitchRow(
                                title = "Block app redirects & pop-ups",
                                subtitle = "Keep video links inside the in-app browser",
                                checked = blockPopups,
                                palette = palette,
                                onCheckedChange = {
                                    blockPopups = it
                                    BrowserStorage.setBlockPopups(context, it)
                                }
                            )

                            BrowserSettingSwitchRow(
                                title = "Ad & tracker blocker",
                                subtitle = "Blocks intrusive ad networks ($blockedAdsCount blocked this session)",
                                checked = adBlockEnabled,
                                palette = palette,
                                onCheckedChange = {
                                    adBlockEnabled = it
                                    BrowserStorage.setAdBlockEnabled(context, it)
                                }
                            )

                            BrowserSettingSwitchRow(
                                title = "Force Dark Web Mode",
                                subtitle = "Applies comfortable dark styling to bright web pages",
                                checked = darkWebMode,
                                palette = palette,
                                onCheckedChange = {
                                    darkWebMode = it
                                    BrowserStorage.setDarkWebMode(context, it)
                                    applySettingsToAllWebViews()
                                }
                            )

                            // Default Search Engine selector
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Default search engine", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    BrowserSearchEngine.values().forEach { eng ->
                                        val selected = searchEngine == eng
                                        Surface(
                                            shape = RoundedCornerShape(9.dp),
                                            color = if (selected) palette.accent else palette.surfaceSubtle,
                                            border = BorderStroke(1.dp, if (selected) palette.accent else palette.border),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(9.dp))
                                                .clickable {
                                                    searchEngine = eng
                                                    BrowserStorage.setSearchEngine(context, eng)
                                                }
                                        ) {
                                            Text(
                                                text = eng.displayName,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (selected) palette.onAccent else palette.textSecondary,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Page Text Zoom selector
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Text size ($textZoomPercent%)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(85, 100, 115, 130).forEach { z ->
                                        val selected = textZoomPercent == z
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (selected) palette.accent else palette.surfaceSubtle,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    textZoomPercent = z
                                                    BrowserStorage.setTextZoom(context, z)
                                                    applySettingsToAllWebViews()
                                                }
                                        ) {
                                            Text(
                                                text = "$z%",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (selected) palette.onAccent else palette.textSecondary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(thickness = 1.dp, color = palette.divider)

                            // Clear Cookies & Clear Cache action buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val cm = CookieManager.getInstance()
                                        cm.removeAllCookies {
                                            cm.flush()
                                        }
                                        Toast.makeText(context, "All browser cookies cleared", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Clear Cookies", fontSize = 12.sp, color = palette.danger, fontWeight = FontWeight.SemiBold)
                                }

                                OutlinedButton(
                                    onClick = {
                                        tabWebViews.values.forEach { it.clearCache(true) }
                                        WebStorage.getInstance().deleteAllData()
                                        Toast.makeText(context, "Cache & site data cleared", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Clear Cache", fontSize = 12.sp, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    BrowserPanelSheet.SITE_INFO -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 26.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(if (isSecureHttps) palette.successContainer else palette.dangerContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    BrowserLockGlyph(
                                        isSecure = isSecureHttps,
                                        color = if (isSecureHttps) palette.success else palette.danger
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isSecureHttps) "Connection is secure (HTTPS)" else "Not secure (HTTP)",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = displayHost.ifBlank { currentWebUrl },
                                        fontSize = 12.sp,
                                        color = palette.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.surfaceSubtle,
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("Privacy Shield", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                                        Text("$blockedAdsCount ads & trackers blocked", fontSize = 11.5.sp, color = palette.textMuted)
                                    }
                                    Switch(
                                        checked = adBlockEnabled,
                                        onCheckedChange = {
                                            adBlockEnabled = it
                                            BrowserStorage.setAdBlockEnabled(context, it)
                                        }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        activeSheet = BrowserPanelSheet.NONE
                                        toggleDesktopSite()
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(if (isDesktopMode) "Mobile Site" else "Desktop Site", fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("URL", currentWebUrl))
                                        Toast.makeText(context, "URL copied", Toast.LENGTH_SHORT).show()
                                        activeSheet = BrowserPanelSheet.NONE
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Copy URL", fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    BrowserPanelSheet.DETECTED_MEDIA -> {
                        val mediaUrls = activeDetectedVideo.sources.ifEmpty {
                            listOfNotNull(activeDetectedVideo.url.takeIf { it.isNotBlank() })
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 26.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Detected Videos (${mediaUrls.size})",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Tap any detected stream to send directly to the Video Downloader.",
                                fontSize = 12.sp,
                                color = palette.textMuted
                            )
                            mediaUrls.forEachIndexed { idx, mediaUrl ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = palette.surfaceSubtle,
                                    border = BorderStroke(1.dp, palette.accentBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            activeSheet = BrowserPanelSheet.NONE
                                            triggerDownloadCurrentVideo(mediaUrl)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(palette.accent),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            BrowserDownloadGlyph(color = palette.onAccent)
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (idx == 0) pageTitle.ifBlank { "Primary Video" } else "Video Stream #${idx + 1}",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = mediaUrl,
                                                fontSize = 11.sp,
                                                color = palette.textMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    BrowserPanelSheet.NONE -> Unit
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createConfiguredWebView(
    context: Context,
    tab: BrowserTabState,
    isDesktopMode: Boolean,
    cookiesEnabled: Boolean,
    thirdPartyCookies: Boolean,
    jsEnabled: Boolean,
    blockPopups: Boolean,
    adBlockEnabledProvider: () -> Boolean,
    darkWebModeProvider: () -> Boolean,
    textZoomPercent: Int,
    onSync: (WebView?, String?, String?) -> Unit,
    onLoadingChanged: (Boolean) -> Unit,
    onProgressChanged: (Int) -> Unit,
    onRecordHistory: (String, String) -> Unit,
    onFindResults: (Int, Int) -> Unit,
    onAdBlocked: () -> Unit,
    onVideoDetected: (DetectedTabVideo) -> Unit,
    onSniffedMediaUrl: (String) -> Unit,
    onShowCustomView: (View, WebChromeClient.CustomViewCallback?) -> Unit,
    onHideCustomView: () -> Unit
): WebView {
    val mainHandler = Handler(Looper.getMainLooper())
    return WebView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        setLayerType(View.LAYER_TYPE_HARDWARE, null)

        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(cookiesEnabled && !tab.isIncognito)
        cm.setAcceptThirdPartyCookies(this, cookiesEnabled && thirdPartyCookies && !tab.isIncognito)

        settings.apply {
            javaScriptEnabled = jsEnabled
            domStorageEnabled = true
            databaseEnabled = true
            useWideViewPort = true
            loadWithOverviewMode = isDesktopMode
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            javaScriptCanOpenWindowsAutomatically = !blockPopups
            textZoom = textZoomPercent
            userAgentString = if (isDesktopMode) DESKTOP_USER_AGENT else MOBILE_USER_AGENT
            if (tab.isIncognito) {
                cacheMode = WebSettings.LOAD_NO_CACHE
            }
        }

        // JavaScript bridge for instant real-time auto video detection
        addJavascriptInterface(
            object {
                @JavascriptInterface
                fun onVideoState(jsonPayload: String?) {
                    if (jsonPayload.isNullOrBlank()) return
                    try {
                        val obj = JSONObject(jsonPayload)
                        val hasVideo = obj.optBoolean("hasVideo", false)
                        val url = obj.optString("url", "")
                        val title = obj.optString("title", "")
                        val count = obj.optInt("count", if (hasVideo) 1 else 0)
                        val sourcesArr = obj.optJSONArray("sources")
                        val sources = buildList {
                            if (sourcesArr != null) {
                                for (i in 0 until sourcesArr.length()) {
                                    val s = sourcesArr.optString(i, "")
                                    if (s.startsWith("http")) add(s)
                                }
                            }
                        }
                        mainHandler.post {
                            onVideoDetected(
                                DetectedTabVideo(
                                    url = if (hasVideo) url else "",
                                    title = title,
                                    hasVideo = hasVideo,
                                    videoCount = if (hasVideo) maxOf(1, count) else 0,
                                    sources = if (hasVideo) sources else emptyList()
                                )
                            )
                        }
                    } catch (_: Exception) {}
                }
            },
            "AndroidVideoDetector"
        )

        setFindListener { activeMatchOrdinal, numberOfMatches, _ ->
            onFindResults(activeMatchOrdinal, numberOfMatches)
        }

        webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val reqUri = request?.url ?: return super.shouldInterceptRequest(view, request)
                val urlStr = reqUri.toString()
                if (adBlockEnabledProvider() && !request.isForMainFrame && isAdOrTrackerHost(reqUri.host)) {
                    mainHandler.post { onAdBlocked() }
                    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                }
                if (isSniffableVideoRequest(urlStr)) {
                    mainHandler.post { onSniffedMediaUrl(urlStr) }
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val reqUri = request?.url ?: return false
                val scheme = reqUri.scheme?.lowercase() ?: ""
                if (scheme == "http" || scheme == "https") {
                    if (request.isForMainFrame) {
                        onSync(view, reqUri.toString(), null)
                    }
                    return false
                }
                if (scheme == "intent") {
                    val fallback = extractIntentFallbackUrl(reqUri.toString())
                    if (!fallback.isNullOrBlank()) {
                        view?.loadUrl(fallback)
                    }
                    return true
                }
                return blockPopups
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                onLoadingChanged(true)
                onVideoDetected(DetectedTabVideo())
                onSync(view, url, null)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                onLoadingChanged(false)
                onSync(view, url, view?.title)
                val finalUrl = url ?: view?.url ?: ""
                if (finalUrl.startsWith("http")) {
                    onRecordHistory(finalUrl, view?.title ?: finalUrl)
                }
                view?.evaluateJavascript(AUTO_VIDEO_WATCHER_JS, null)
                if (darkWebModeProvider()) {
                    view?.evaluateJavascript(FORCE_DARK_WEB_JS, null)
                }
            }

            override fun doUpdateVisitedHistory(
                view: WebView?,
                url: String?,
                isReload: Boolean
            ) {
                super.doUpdateVisitedHistory(view, url, isReload)
                onSync(view, url, view?.title)
                if (!url.isNullOrBlank() && url.startsWith("http") && !isReload) {
                    onRecordHistory(url, view?.title ?: url)
                }
                view?.evaluateJavascript(AUTO_VIDEO_WATCHER_JS, null)
            }
        }

        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                super.onProgressChanged(view, newProgress)
                onProgressChanged(newProgress)
                onSync(view, null, null)
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                super.onReceivedTitle(view, title)
                onSync(view, null, title)
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view != null) {
                    onShowCustomView(view, callback)
                }
            }

            override fun onHideCustomView() {
                onHideCustomView()
            }
        }

        if (tab.url != BROWSER_HOME_URL && tab.url.isNotBlank()) {
            loadUrl(tab.url)
        }
    }
}

@Composable
private fun BrowserHomeStartPage(
    isIncognito: Boolean,
    searchEngine: BrowserSearchEngine,
    blockedAdsCount: Int,
    bookmarks: List<BrowserBookmark>,
    recentHistory: List<BrowserHistoryEntry>,
    palette: ResolvedAccentPalette,
    onSelectEngine: (BrowserSearchEngine) -> Unit,
    onOpenUrl: (String) -> Unit,
    onFocusSearch: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isIncognito) Color(0xFF0F172A) else palette.canvas)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Brand Header + Privacy Shield Badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isIncognito) "Incognito Browser" else "Quick Browse",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isIncognito) Color.White else palette.textPrimary
                )
                Text(
                    text = if (isIncognito) "Private session · Zero history & cookies saved" else "Auto video detection enabled",
                    fontSize = 12.sp,
                    color = if (isIncognito) Color(0xFF94A3B8) else palette.textMuted
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = palette.successContainer,
                border = BorderStroke(1.dp, palette.success.copy(alpha = 0.35f))
            ) {
                Text(
                    text = "$blockedAdsCount ads blocked",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.onSuccessContainer,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                )
            }
        }

        // Interactive Omnibox Search Trigger + Engine Switcher
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isIncognito) Color(0xFF1E293B) else palette.surface,
            border = BorderStroke(1.2.dp, palette.accentBorder),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { onFocusSearch() }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BrowserLockGlyph(isSecure = true, color = palette.accent)
                Text(
                    text = "Search ${searchEngine.displayName} or enter web address...",
                    fontSize = 13.5.sp,
                    color = palette.textMuted,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Search Engine Selector Chips
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(BrowserSearchEngine.values().toList()) { eng ->
                val selected = searchEngine == eng
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) palette.accent else (if (isIncognito) Color(0xFF1E293B) else palette.surface),
                    border = BorderStroke(1.dp, if (selected) palette.accent else palette.border),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectEngine(eng) }
                ) {
                    Text(
                        text = eng.displayName,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) palette.onAccent else (if (isIncognito) Color(0xFFE2E8F0) else palette.textSecondary),
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Speed Dial Grid (2 rows x 4 crisp tiles)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Quick Access",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (isIncognito) Color.White else palette.textPrimary
            )
            BROWSER_QUICK_DIAL_SITES.chunked(4).forEach { rowSites ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowSites.forEach { site ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isIncognito) Color(0xFF1E293B) else palette.surface,
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onOpenUrl(site.url) }
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(Color(site.tintHex)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = site.badge,
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                Text(
                                    text = site.label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isIncognito) Color(0xFFE2E8F0) else palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }

        // Saved Bookmarks Strip
        if (bookmarks.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Bookmarks",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isIncognito) Color.White else palette.textPrimary
                    )
                    Text(
                        text = "See all",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.accentText,
                        modifier = Modifier.clickable { onOpenBookmarks() }
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(bookmarks.take(8)) { bm ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isIncognito) Color(0xFF1E293B) else palette.surface,
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier
                                .widthIn(min = 120.dp, max = 175.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onOpenUrl(bm.url) }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = bm.title,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isIncognito) Color.White else palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = bm.url.removePrefix("https://").removePrefix("http://").removePrefix("www."),
                                    fontSize = 10.sp,
                                    color = palette.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recently Visited Sites (Hidden in Incognito)
        if (!isIncognito && recentHistory.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recently Visited",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "History",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.accentText,
                        modifier = Modifier.clickable { onOpenHistory() }
                    )
                }
                recentHistory.take(5).forEach { entry ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onOpenUrl(entry.url) }
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = entry.title,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = entry.url,
                                fontSize = 10.5.sp,
                                color = palette.textMuted,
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

@Composable
private fun BrowserOmniboxSuggestionsOverlay(
    query: String,
    searchEngine: BrowserSearchEngine,
    bookmarks: List<BrowserBookmark>,
    history: List<BrowserHistoryEntry>,
    palette: ResolvedAccentPalette,
    onSelectUrl: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboardText = remember(query) {
        try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    val trimmed = query.trim()
    val matchingBookmarks = remember(trimmed, bookmarks) {
        if (trimmed.isBlank()) bookmarks.take(4)
        else bookmarks.filter {
            it.title.contains(trimmed, ignoreCase = true) || it.url.contains(trimmed, ignoreCase = true)
        }.take(4)
    }
    val matchingHistory = remember(trimmed, history) {
        if (trimmed.isBlank()) history.take(5)
        else history.filter {
            it.title.contains(trimmed, ignoreCase = true) || it.url.contains(trimmed, ignoreCase = true)
        }.take(5)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas.copy(alpha = 0.97f))
            .clickable(enabled = true, onClick = onDismiss)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Instant Paste & Go Chip
        if (!clipboardText.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.accentContainer,
                border = BorderStroke(1.dp, palette.accentBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectUrl(clipboardText) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Paste & Go", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = palette.onAccentContainer)
                    Text(
                        text = clipboardText,
                        fontSize = 12.sp,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Direct Search Option
        if (trimmed.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectUrl(trimmed) }
            ) {
                Text(
                    text = if (trimmed.contains(".") && !trimmed.contains(" ")) {
                        "Go to $trimmed"
                    } else {
                        "Search ${searchEngine.displayName} for \"$trimmed\""
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.accentText,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Matching Bookmarks & History
        val combined = buildList {
            matchingBookmarks.forEach { add(Triple("Bookmark", it.title, it.url)) }
            matchingHistory.forEach { h ->
                if (none { it.third.equals(h.url, ignoreCase = true) }) {
                    add(Triple("History", h.title, h.url))
                }
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(combined) { (tag, title, url) ->
                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .clickable { onSelectUrl(url) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(url, fontSize = 10.5.sp, color = palette.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(tag, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = palette.textMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowserSettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    palette: ResolvedAccentPalette,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
            Text(subtitle, fontSize = 11.sp, color = palette.textMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent
            )
        )
    }
}

@Composable
private fun BrowserLabeledNavButton(
    label: String,
    enabled: Boolean,
    labelColor: Color,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .widthIn(min = 54.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        icon()
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = labelColor,
            maxLines = 1
        )
    }
}

// ── Crisp Custom Vector Glyphs ──

@Composable
private fun BrowserMinimizeGlyph(color: Color) {
    Canvas(modifier = Modifier.size(16.dp)) {
        val stroke = Stroke(width = 2.1.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val path = Path().apply {
            moveTo(size.width * 0.22f, size.height * 0.36f)
            lineTo(size.width * 0.50f, size.height * 0.64f)
            lineTo(size.width * 0.78f, size.height * 0.36f)
        }
        drawPath(path, color = color, style = stroke)
    }
}

@Composable
private fun BrowserStarGlyph(filled: Boolean, color: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outer = size.minDimension * 0.44f
        val inner = outer * 0.44f
        val path = Path()
        for (i in 0 until 10) {
            val angle = Math.toRadians((-90.0 + i * 36.0))
            val r = if (i % 2 == 0) outer else inner
            val x = cx + (r * kotlin.math.cos(angle)).toFloat()
            val y = cy + (r * kotlin.math.sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        if (filled) {
            drawPath(path, color = color)
        } else {
            drawPath(path, color = color, style = Stroke(width = 1.7.dp.toPx(), join = StrokeJoin.Round))
        }
    }
}

@Composable
private fun BrowserShareGlyph(color: Color) {
    Canvas(modifier = Modifier.size(17.dp)) {
        val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
        val r = 2.3.dp.toPx()
        val p1 = Offset(size.width * 0.74f, size.height * 0.24f)
        val p2 = Offset(size.width * 0.26f, size.height * 0.50f)
        val p3 = Offset(size.width * 0.74f, size.height * 0.76f)
        drawLine(color, p2, p1, strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(color, p2, p3, strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawCircle(color, r, p1)
        drawCircle(color, r, p2)
        drawCircle(color, r, p3)
    }
}

@Composable
private fun BrowserCloseGlyph(color: Color, sizeDp: Int = 16) {
    Canvas(modifier = Modifier.size(sizeDp.dp)) {
        val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        val pad = size.width * 0.22f
        drawLine(color, Offset(pad, pad), Offset(size.width - pad, size.height - pad), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(color, Offset(size.width - pad, pad), Offset(pad, size.height - pad), strokeWidth = stroke.width, cap = StrokeCap.Round)
    }
}

@Composable
private fun BrowserLockGlyph(isSecure: Boolean, color: Color) {
    Canvas(modifier = Modifier.size(14.dp)) {
        val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.18f, h * 0.46f),
            size = Size(w * 0.64f, h * 0.44f),
            cornerRadius = CornerRadius(2.dp.toPx()),
            style = stroke
        )
        val shackle = Path().apply {
            moveTo(w * 0.30f, h * 0.46f)
            lineTo(w * 0.30f, h * 0.30f)
            cubicTo(w * 0.30f, h * 0.10f, w * 0.70f, h * 0.10f, w * 0.70f, if (isSecure) h * 0.30f else h * 0.22f)
            if (isSecure) lineTo(w * 0.70f, h * 0.46f)
        }
        drawPath(shackle, color = color, style = stroke)
    }
}

@Composable
private fun BrowserRefreshGlyph(color: Color) {
    Canvas(modifier = Modifier.size(17.dp)) {
        val stroke = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val inset = size.width * 0.16f
        drawArc(
            color = color,
            startAngle = -55f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = Size(size.width - inset * 2f, size.height - inset * 2f),
            style = stroke
        )
        val tip = Offset(size.width * 0.80f, size.height * 0.34f)
        val arrow = Path().apply {
            moveTo(tip.x - 4.dp.toPx(), tip.y - 1.dp.toPx())
            lineTo(tip.x, tip.y)
            lineTo(tip.x - 0.5.dp.toPx(), tip.y - 4.5.dp.toPx())
        }
        drawPath(arrow, color = color, style = stroke)
    }
}

@Composable
private fun BrowserMoreGlyph(color: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val cx = size.width / 2f
        val r = 1.6.dp.toPx()
        drawCircle(color, r, Offset(cx, size.height * 0.24f))
        drawCircle(color, r, Offset(cx, size.height * 0.50f))
        drawCircle(color, r, Offset(cx, size.height * 0.76f))
    }
}

@Composable
private fun BrowserDownloadGlyph(color: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val cx = size.width / 2f
        drawLine(color, Offset(cx, size.height * 0.16f), Offset(cx, size.height * 0.64f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        val chevron = Path().apply {
            moveTo(cx - size.width * 0.22f, size.height * 0.46f)
            lineTo(cx, size.height * 0.68f)
            lineTo(cx + size.width * 0.22f, size.height * 0.46f)
        }
        drawPath(chevron, color = color, style = stroke)
        drawLine(color, Offset(size.width * 0.20f, size.height * 0.84f), Offset(size.width * 0.80f, size.height * 0.84f), strokeWidth = stroke.width, cap = StrokeCap.Round)
    }
}

@Composable
private fun BrowserChevronGlyph(pointsLeft: Boolean, color: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val stroke = Stroke(width = 2.1.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val path = Path().apply {
            if (pointsLeft) {
                moveTo(size.width * 0.62f, size.height * 0.22f)
                lineTo(size.width * 0.34f, size.height * 0.50f)
                lineTo(size.width * 0.62f, size.height * 0.78f)
            } else {
                moveTo(size.width * 0.38f, size.height * 0.22f)
                lineTo(size.width * 0.66f, size.height * 0.50f)
                lineTo(size.width * 0.38f, size.height * 0.78f)
            }
        }
        drawPath(path, color = color, style = stroke)
    }
}

@Composable
private fun BrowserHomeGlyph(color: Color) {
    Canvas(modifier = Modifier.size(19.dp)) {
        val stroke = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = size.width
        val h = size.height
        val roof = Path().apply {
            moveTo(w * 0.14f, h * 0.48f)
            lineTo(w * 0.50f, h * 0.16f)
            lineTo(w * 0.86f, h * 0.48f)
        }
        drawPath(roof, color = color, style = stroke)
        val body = Path().apply {
            moveTo(w * 0.24f, h * 0.46f)
            lineTo(w * 0.24f, h * 0.84f)
            lineTo(w * 0.76f, h * 0.84f)
            lineTo(w * 0.76f, h * 0.46f)
        }
        drawPath(body, color = color, style = stroke)
    }
}

@Composable
private fun BrowserExitGlyph(color: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val stroke = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = size.width
        val h = size.height
        // Door frame
        val door = Path().apply {
            moveTo(w * 0.52f, h * 0.18f)
            lineTo(w * 0.20f, h * 0.18f)
            lineTo(w * 0.20f, h * 0.82f)
            lineTo(w * 0.52f, h * 0.82f)
        }
        drawPath(door, color = color, style = stroke)
        // Outward exit arrow
        drawLine(color, Offset(w * 0.44f, h * 0.50f), Offset(w * 0.84f, h * 0.50f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        val head = Path().apply {
            moveTo(w * 0.68f, h * 0.34f)
            lineTo(w * 0.84f, h * 0.50f)
            lineTo(w * 0.68f, h * 0.66f)
        }
        drawPath(head, color = color, style = stroke)
    }
}

private fun parseJsStringResult(raw: String?): String? {
    if (raw.isNullOrBlank() || raw == "null" || raw == "undefined") return null
    return try {
        val value = JSONTokener(raw).nextValue()
        (value as? String)?.trim()?.takeIf { it.isNotEmpty() }
    } catch (_: Exception) {
        raw.trim().removeSurrounding("\"").replace("\\/", "/").takeIf { it.isNotEmpty() }
    }
}

private fun extractIntentFallbackUrl(intentUrl: String): String? {
    val marker = "S.browser_fallback_url="
    val idx = intentUrl.indexOf(marker)
    if (idx == -1) return null
    val rest = intentUrl.substring(idx + marker.length)
    val endIdx = rest.indexOf(';')
    val encoded = if (endIdx != -1) rest.substring(0, endIdx) else rest
    return try {
        Uri.decode(encoded).takeIf { it.startsWith("http://") || it.startsWith("https://") }
    } catch (_: Exception) {
        null
    }
}

private fun formatWebUrl(input: String, engine: BrowserSearchEngine = BrowserSearchEngine.GOOGLE): String {
    val trimmed = input.trim()
    if (trimmed.equals(BROWSER_HOME_URL, ignoreCase = true)) return BROWSER_HOME_URL
    if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
        return trimmed
    }
    if (trimmed.contains(".") && !trimmed.contains(" ")) {
        return "https://$trimmed"
    }
    return "${engine.searchPrefix}${java.net.URLEncoder.encode(trimmed, "UTF-8")}"
}

fun formatWebUrl(input: String): String = formatWebUrl(input, BrowserSearchEngine.GOOGLE)
