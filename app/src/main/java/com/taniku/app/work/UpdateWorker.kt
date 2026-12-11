package com.taniku.app.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.taniku.app.BuildConfig
import com.taniku.app.R
import com.taniku.app.data.LocalStore
import com.taniku.app.data.StorageKeys
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/** Cek update berkala saat aplikasi tidak sedang dibuka. */
class UpdateWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val store = LocalStore(applicationContext)
        try {
            val beta = store.get(StorageKeys.BETA) == "1"
            val manifest = if (beta) "version-beta.json" else "version.json"
            val url = BuildConfig.SITE_URL.trimEnd('/') + "/$manifest?t=" + System.currentTimeMillis()
            val request = Request.Builder().url(url).build()
            CLIENT.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    // 429/5xx bersifat sementara; 4xx lain permanen.
                    return@withContext if (response.code == 429 || response.code >= 500) {
                        Result.retry()
                    } else {
                        Result.failure()
                    }
                }
                val body = response.body?.string() ?: return@withContext Result.failure()
                val info = try {
                    JSONObject(body)
                } catch (e: Exception) {
                    return@withContext Result.failure()
                }
                val latest = info.optInt("versionCode", 0)
                if (latest <= BuildConfig.VERSION_CODE) return@withContext Result.success()

                // Kunci notifikasi yang sama dengan aplikasi (bukan prefs terpisah).
                val notified = store.get(StorageKeys.UPDATE_NOTIFIED)?.toIntOrNull() ?: 0
                if (notified >= latest) {
                    return@withContext Result.success()
                }
                if (!canNotify()) return@withContext Result.success()

                notifyUpdate(
                    info.optString("versionName", latest.toString()),
                    info.optString("apkUrl", BuildConfig.APK_URL),
                )
                store.set(StorageKeys.UPDATE_NOTIFIED, latest.toString())
                Result.success()
            }
        } catch (e: java.io.IOException) {
            Result.retry()
        } catch (e: Exception) {
            Result.failure()
        }
    }

    private fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED

    private fun notifyUpdate(version: String, apkUrl: String) {
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "Update Taniku", NotificationManager.IMPORTANCE_DEFAULT),
            )
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(apkUrl))
        val pending = PendingIntent.getActivity(
            applicationContext,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL)
            .setSmallIcon(R.drawable.ic_update)
            .setContentTitle("Taniku $version tersedia")
            .setContentText("Ketuk untuk mengunduh APK terbaru.")
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        try {
            manager.notify(NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
        }
    }

    private companion object {
        const val CHANNEL = "taniku-update"
        const val NOTIFICATION_ID = 1001
        val CLIENT: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
            .callTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
            .build()
    }
}
