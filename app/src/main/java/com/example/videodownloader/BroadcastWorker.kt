package com.example.videodownloader

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

class BroadcastWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val bUrl = URL("https://video-downloader-telemetry.arvindminz158.workers.dev/api/active-broadcast")
            val conn = (bUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4000
                readTimeout = 4000
            }

            if (conn.responseCode == 200) {
                val jsonStr = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(jsonStr)
                val id = json.optInt("id", 0)
                val title = json.optString("title", "")
                val message = json.optString("message", "")
                val actionUrl = json.optString("action_url", "")

                if (id > 0 && title.isNotBlank() && message.isNotBlank()) {
                    val prefs = applicationContext.getSharedPreferences("broadcast_prefs", Context.MODE_PRIVATE)
                    val lastDismissedId = prefs.getInt("dismissed_broadcast_id", 0)
                    val lastNotifiedId = prefs.getInt("notified_broadcast_id", 0)

                    // If user has not dismissed or been notified of this broadcast, post background system notification!
                    if (id > lastDismissedId && id > lastNotifiedId) {
                        NotificationHelper.showBroadcastNotification(applicationContext, id, title, message, actionUrl)
                        prefs.edit().putInt("notified_broadcast_id", id).apply()
                    }
                }
            }
            Result.success()
        } catch (e: Exception) {
            Log.w("BroadcastWorker", "Background broadcast check failed", e)
            Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "realtime_broadcast_worker"

        fun schedulePeriodicCheck(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<BroadcastWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
