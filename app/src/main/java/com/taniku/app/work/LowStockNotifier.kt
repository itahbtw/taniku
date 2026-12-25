package com.taniku.app.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.taniku.app.MainActivity
import com.taniku.app.R
import com.taniku.app.data.formatAngka
import com.taniku.app.data.num
import com.taniku.app.data.text
import org.json.JSONObject

/**
 * Notifikasi lokal untuk stok Saprotan yang jatuh di bawah batas minimum.
 * Memakai izin POST_NOTIFICATIONS yang sudah diminta MainActivity; tidak
 * menambah library atau mengubah data/sinkronisasi.
 */
object LowStockNotifier {
    private const val CHANNEL = "taniku-stok"
    private const val NOTIFICATION_ID = 1002

    fun check(context: Context, rows: List<JSONObject>, stokEfektif: (JSONObject) -> Double) {
        val low = rows.filter { row ->
            val min = row.num("stokMin")
            min > 0 && stokEfektif(row) < min
        }
        if (low.isEmpty()) return
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val app = context.applicationContext
        val manager = app.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "Stok menipis", NotificationManager.IMPORTANCE_DEFAULT),
            )
        }
        val first = low.first()
        val details = low.take(3).joinToString(", ") { row ->
            "${row.text("nama")} (${formatAngka(stokEfektif(row))} ${row.text("satuan")})"
        }
        val intent = Intent(app, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            app,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val title = if (low.size == 1) {
            "Stok menipis: ${first.text("nama")}"
        } else {
            "${low.size} stok Saprotan menipis"
        }
        val notification = NotificationCompat.Builder(app, CHANNEL)
            .setSmallIcon(R.drawable.ic_update)
            .setContentTitle(title)
            .setContentText(details)
            .setStyle(NotificationCompat.BigTextStyle().bigText(details))
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        try {
            manager.notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
        }
    }
}
