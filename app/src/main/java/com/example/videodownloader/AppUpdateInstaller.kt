package com.example.videodownloader

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object AppUpdateInstaller {
    private const val TAG = "AppUpdateInstaller"

    /**
     * Compares two version strings (e.g. "1.1.9" vs "1.1.8" or "v1.2.0" vs "v1.1.9").
     * Returns true ONLY if [targetVersion] is strictly HIGHER than [currentVersion].
     */
    fun isVersionHigher(targetVersion: String?, currentVersion: String?): Boolean {
        if (targetVersion.isNullOrBlank() || currentVersion.isNullOrBlank()) return false

        val cleanTarget = targetVersion.trim().removePrefix("v").removePrefix("V")
        val cleanCurrent = currentVersion.trim().removePrefix("v").removePrefix("V")

        if (cleanTarget.isBlank() || cleanCurrent.isBlank()) return false
        if (cleanTarget == cleanCurrent) return false

        val targetParts = cleanTarget.split(".").mapNotNull { it.takeWhile { c -> c.isDigit() }.toIntOrNull() }
        val currentParts = cleanCurrent.split(".").mapNotNull { it.takeWhile { c -> c.isDigit() }.toIntOrNull() }

        if (targetParts.isEmpty() || currentParts.isEmpty()) return false

        val maxLength = maxOf(targetParts.size, currentParts.size)
        for (i in 0 until maxLength) {
            val targetNum = targetParts.getOrElse(i) { 0 }
            val currentNum = currentParts.getOrElse(i) { 0 }
            if (targetNum > currentNum) return true
            if (targetNum < currentNum) return false
        }
        return false
    }

    /**
     * Extracts version string (e.g. "1.1.9") from an update title, filename, or URL.
     */
    fun extractVersion(text: String?): String? {
        if (text.isNullOrBlank()) return null
        val regex = Regex("""v?(\d+\.\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE)
        val match = regex.find(text)
        return match?.groupValues?.get(1)
    }

    /**
     * Checks if a downloaded update item represents a version strictly higher than [installedVersionName].
     */
    fun isUpdateItemHigherThanInstalled(item: DownloadItem, installedVersionName: String): Boolean {
        val versionInTitle = extractVersion(item.title)
        val versionInPath = item.savedPath?.let { extractVersion(it) }
        val versionInUrl = extractVersion(item.url)

        val foundVersion = versionInTitle ?: versionInPath ?: versionInUrl ?: return false
        return isVersionHigher(foundVersion, installedVersionName)
    }

    /**
     * Downloads an APK from [downloadUrl] and launches the Android Package Installer.
     */
    suspend fun downloadAndInstallApk(
        context: Context,
        downloadUrl: String,
        onProgress: (Int) -> Unit
    ) = withContext(Dispatchers.IO) {
        try {
            // Check Android 8.0+ Unknown Sources Permission
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (!context.packageManager.canRequestPackageInstalls()) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "Please allow 'Install unknown apps' permission to update", Toast.LENGTH_LONG).show()
                        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                            data = Uri.parse("package:${context.packageName}")
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    }
                    return@withContext
                }
            }

            // Direct APK stream download
            val apkFile = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "VideoDownloader_update.apk")
            if (apkFile.exists()) apkFile.delete()

            val url = URL(downloadUrl)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                instanceFollowRedirects = true
            }

            val totalSize = connection.contentLength
            val inputStream = connection.inputStream
            val outputStream = apkFile.outputStream()

            val buffer = ByteArray(8192)
            var bytesRead: Int
            var totalRead = 0L

            while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                outputStream.write(buffer, 0, bytesRead)
                totalRead += bytesRead
                if (totalSize > 0) {
                    val progress = ((totalRead * 100) / totalSize).toInt()
                    withContext(Dispatchers.Main) {
                        onProgress(progress)
                    }
                }
            }

            outputStream.flush()
            outputStream.close()
            inputStream.close()

            withContext(Dispatchers.Main) {
                onProgress(100)
                installApk(context, apkFile)
            }
        } catch (e: Exception) {
            Log.e(TAG, "In-app update download failed", e)
            withContext(Dispatchers.Main) {
                // Fallback: Open in browser / Google Drive if direct APK download fails
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(downloadUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }
    }

    fun installApk(context: Context, apkFile: File) {
        Handler(Looper.getMainLooper()).post {
            try {
                val authority = "${context.packageName}.provider"
                val contentUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    FileProvider.getUriForFile(context.applicationContext, authority, apkFile)
                } else {
                    Uri.fromFile(apkFile)
                }

                val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(contentUri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }

                val chooserIntent = Intent.createChooser(viewIntent, "Open APK with").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }

                context.applicationContext.startActivity(chooserIntent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to launch package installer chooser", e)
                Toast.makeText(context.applicationContext, "Failed to open APK file: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
