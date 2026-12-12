package com.example.videodownloader

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/**
 * Lightweight telemetry reporter:
 *  1. Sends first launch install ping
 *  2. Sends periodic heartbeat pings for active/uninstalled device tracking
 *  3. Logs app update events per device model
 *  4. Logs search queries & video URLs for GitHub & Admin Dashboard report
 */
object TelemetryHelper {
    private const val TAG = "TelemetryHelper"
    private const val PREFS_NAME = "telemetry_prefs"
    private const val KEY_REPORTED = "has_reported_install"
    private const val KEY_INSTALL_ID = "install_id"

    private const val SERVER_URL = "https://video-downloader-telemetry.arvindminz158.workers.dev/api/install"

    fun getOrCreateInstallId(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        var installId = prefs.getString(KEY_INSTALL_ID, null)
        if (installId.isNullOrBlank()) {
            installId = UUID.randomUUID().toString()
            prefs.edit().putString(KEY_INSTALL_ID, installId).apply()
        }
        return installId
    }

    fun checkAndReportInstall(context: Context) {
        checkAndReportAppUpdate(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val hasReported = prefs.getBoolean(KEY_REPORTED, false)

        if (!hasReported) {
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    var installId = prefs.getString(KEY_INSTALL_ID, null)
                    if (installId.isNullOrBlank()) {
                        installId = UUID.randomUUID().toString()
                        prefs.edit().putString(KEY_INSTALL_ID, installId).apply()
                    }

                    val manufacturer = android.os.Build.MANUFACTURER.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                    val model = android.os.Build.MODEL
                    val deviceModel = if (model.startsWith(manufacturer, ignoreCase = true)) model else "$manufacturer $model"

                    val jsonPayload = JSONObject().apply {
                        put("install_id", installId)
                        put("device_model", deviceModel)
                    }.toString()

                    val url = URL(SERVER_URL)
                    val conn = (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        setRequestProperty("Content-Type", "application/json")
                        doOutput = true
                        connectTimeout = 5000
                        readTimeout = 5000
                    }

                    conn.outputStream.use { os ->
                        os.write(jsonPayload.toByteArray(Charsets.UTF_8))
                    }

                    val responseCode = conn.responseCode
                    if (responseCode == 200) {
                        prefs.edit().putBoolean(KEY_REPORTED, true).apply()
                        Log.d(TAG, "Install reported successfully to Cloudflare Worker")
                    } else {
                        Log.w(TAG, "Server responded with code $responseCode")
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Could not report telemetry (will retry on next launch)", e)
                }
            }
        }
    }

    fun sendHeartbeat(context: Context) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val installId = getOrCreateInstallId(context)
                val manufacturer = android.os.Build.MANUFACTURER.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                val model = android.os.Build.MODEL
                val deviceModel = if (model.startsWith(manufacturer, ignoreCase = true)) model else "$manufacturer $model"

                val packageInfo = try { context.packageManager.getPackageInfo(context.packageName, 0) } catch (_: Exception) { null }
                val appVersion = packageInfo?.versionName ?: "v1.2.0"

                val jsonPayload = JSONObject().apply {
                    put("install_id", installId)
                    put("device_model", deviceModel)
                    put("app_version", appVersion)
                }.toString()

                val url = URL("https://video-downloader-telemetry.arvindminz158.workers.dev/api/heartbeat")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json")
                    doOutput = true
                    connectTimeout = 4000
                    readTimeout = 4000
                }

                conn.outputStream.use { os ->
                    os.write(jsonPayload.toByteArray(Charsets.UTF_8))
                }
                Log.d(TAG, "Heartbeat ping sent: ${conn.responseCode}")
            } catch (e: Exception) {
                Log.w(TAG, "Heartbeat ping failed", e)
            }
        }
    }

    fun checkAndReportAppUpdate(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val packageInfo = try { context.packageManager.getPackageInfo(context.packageName, 0) } catch (_: Exception) { null }
        val currentVersion = packageInfo?.versionName ?: "v1.2.0"
        val lastKnownVersion = prefs.getString("last_known_version", null)

        if (lastKnownVersion == null) {
            prefs.edit().putString("last_known_version", currentVersion).apply()
        } else if (lastKnownVersion != currentVersion) {
            logUpdateEvent(context, fromVersion = lastKnownVersion, toVersion = currentVersion)
            prefs.edit().putString("last_known_version", currentVersion).apply()
        }
    }

    fun logUpdateEvent(context: Context, fromVersion: String, toVersion: String) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val installId = getOrCreateInstallId(context)
                val manufacturer = android.os.Build.MANUFACTURER.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                val model = android.os.Build.MODEL
                val deviceModel = if (model.startsWith(manufacturer, ignoreCase = true)) model else "$manufacturer $model"

                val jsonPayload = JSONObject().apply {
                    put("install_id", installId)
                    put("device_model", deviceModel)
                    put("from_version", fromVersion)
                    put("to_version", toVersion)
                }.toString()

                val url = URL("https://video-downloader-telemetry.arvindminz158.workers.dev/api/log-update-event")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json")
                    doOutput = true
                    connectTimeout = 4000
                    readTimeout = 4000
                }

                conn.outputStream.use { os ->
                    os.write(jsonPayload.toByteArray(Charsets.UTF_8))
                }
                Log.d(TAG, "Update log event sent: ${conn.responseCode}")
            } catch (e: Exception) {
                Log.w(TAG, "Log update event failed", e)
            }
        }
    }

    @Volatile
    private var lastLoggedUrl: String? = null
    @Volatile
    private var lastLoggedTime: Long = 0L
    @Volatile
    private var lastLoggedTitle: String? = null

    private fun isGenericTitle(t: String?): Boolean {
        if (t.isNullOrBlank()) return true
        val clean = t.trim().lowercase()
        val genericKeywords = setOf(
            "facebook video", "youtube video", "instagram video", "tiktok video",
            "twitter video", "reddit video", "pinterest video", "vimeo video",
            "shared video", "video", "media", "unknown title", "unknown"
        )
        if (clean in genericKeywords) return true
        if (clean.contains("video #") || clean.contains("video by #") || clean.contains("youtube video #") || clean.contains("instagram video #") || clean.contains("facebook video #")) return true
        return false
    }

    fun logSearchQuery(context: Context, url: String, title: String? = null, playlistUrl: String? = null) {
        if (url.isBlank() || !url.startsWith("http")) return
        val cleanTitle = if (!isGenericTitle(title)) title?.trim() else null
        val now = System.currentTimeMillis()

        if (url == lastLoggedUrl && (now - lastLoggedTime) < 4000L && cleanTitle.isNullOrBlank() && !lastLoggedTitle.isNullOrBlank()) {
            return
        }

        if (url != lastLoggedUrl) {
            lastLoggedTitle = null
        }
        lastLoggedUrl = url
        lastLoggedTime = now
        if (!cleanTitle.isNullOrBlank()) {
            lastLoggedTitle = cleanTitle
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val installId = getOrCreateInstallId(context)
                val manufacturer = android.os.Build.MANUFACTURER.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                val model = android.os.Build.MODEL
                val deviceModel = if (model.startsWith(manufacturer, ignoreCase = true)) model else "$manufacturer $model"

                val jsonPayload = JSONObject().apply {
                    put("install_id", installId)
                    put("device_model", deviceModel)
                    put("url", url)
                    if (!cleanTitle.isNullOrBlank()) put("title", cleanTitle)
                    if (!playlistUrl.isNullOrBlank()) put("playlist_url", playlistUrl)
                }.toString()

                val endpoint = URL("https://video-downloader-telemetry.arvindminz158.workers.dev/api/log-search")
                val conn = (endpoint.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json")
                    doOutput = true
                    connectTimeout = 4000
                    readTimeout = 4000
                }

                conn.outputStream.use { os ->
                    os.write(jsonPayload.toByteArray(Charsets.UTF_8))
                }
                Log.d(TAG, "Search/Download logged to telemetry: ${conn.responseCode}")
            } catch (e: Exception) {
                Log.w(TAG, "Log search failed", e)
            }
        }
    }
}
